#!/usr/bin/env python3
"""Can phones cast to this TV? Asks the TV's Cast receiver the question a phone asks first.

    cast.py              ask the receiver to prove itself; needs no adb and changes nothing
    cast.py --repair     Google's own devices, with the setup wizard switched off: load the credentials again
    cast.py --help       this text

Address: TV_HOST, as for the other tools (a port in it is adb's and is not used for Cast).

A phone opens port 8009 and sends the receiver a challenge. A healthy receiver answers with a signature and its
certificate. One that lost its credentials still answers and is still listed on the phone, but cannot sign, and
the phone then says "Untrusted device". That is what happens on Google's own devices after a restart when
com.google.android.tungsten.setupwraith is off (docs/CHROMECAST.md). This looks whether the answer is signed; it
does not check the certificate against Google's, and a phone can still fail for reasons of its own network.

--repair switches the wizard on for a moment, restarts the receiver, waits until it signs, switches the wizard
off again and checks Home. The credentials last until the receiver stops, so it is needed after every restart
of the device. It refuses when the wizard owns the Wi-Fi, because switching it off would then delete the network.

Exit codes: 0 the receiver signs, 1 it does not (or the repair did not help), 2 it could not be asked.
"""
import os
import re
import socket
import ssl
import struct
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import recovery  # noqa: E402  (needs the tools/ directory on the path first)

PORT = 8009
AUTH_NAMESPACE = "urn:x-cast:com.google.cast.tp.deviceauth"
RECEIVER = "com.google.android.apps.mediashell"
RECEIVER_SERVICE = RECEIVER + "/.CastReceiverService"
WIZARD = "com.google.android.tungsten.setupwraith"
MAX_MESSAGE = 65536   # the Cast protocol's own limit
SIGNED, UNSIGNED, REFUSED = "signed", "unsigned", "refused"


# --- Cast's framing: a length, then a protobuf message. Only the few fields used here. ---

def varint(value):
    out = bytearray()
    while value > 0x7F:
        out.append(value & 0x7F | 0x80)
        value >>= 7
    out.append(value)
    return bytes(out)


def field(number, value):
    if isinstance(value, int):
        return varint(number << 3) + varint(value)
    data = value.encode() if isinstance(value, str) else value
    return varint(number << 3 | 2) + varint(len(data)) + data


def read_varint(data, at):
    value = shift = 0
    while True:
        if at >= len(data) or shift > 63:
            raise ValueError("cut off inside a number")
        byte = data[at]
        value |= (byte & 0x7F) << shift
        at += 1
        if byte < 0x80:
            return value, at
        shift += 7


def fields(data):
    """The message's fields as {number: last value}. Raises ValueError on anything that is not one."""
    found, at = {}, 0
    while at < len(data):
        key, at = read_varint(data, at)
        kind = key & 7
        if kind == 0:
            value, at = read_varint(data, at)
        elif kind in (1, 2, 5):
            size = {1: 8, 5: 4}.get(kind)
            if size is None:
                size, at = read_varint(data, at)
            if at + size > len(data):
                raise ValueError("cut off inside a field")
            value, at = data[at:at + size], at + size
        else:
            raise ValueError(f"unknown field type {kind}")
        found[key >> 3] = value
    return found


def challenge():
    """CastMessage: version 2.1.0, any sender to the receiver itself, an empty DeviceAuthMessage.challenge."""
    body = (field(1, 0) + field(2, "sender-0") + field(3, "receiver-0") + field(4, AUTH_NAMESPACE)
            + field(5, 1) + field(7, field(1, b"")))
    return struct.pack(">I", len(body)) + body


def verdict(message):
    """What one CastMessage says about the credentials, or None when it is about something else."""
    outer = fields(message)
    if outer.get(4) != AUTH_NAMESPACE.encode() or not isinstance(outer.get(7), bytes):
        return None
    answer = fields(outer[7])
    if 3 in answer:
        return REFUSED
    if not isinstance(answer.get(2), bytes):
        return None
    response = fields(answer[2])
    return SIGNED if response.get(1) and response.get(2) else UNSIGNED


def read_exactly(stream, size):
    data = b""
    while len(data) < size:
        part = stream.recv(size - len(data))
        if not part:
            raise ConnectionError("the receiver closed the connection")
        data += part
    return data


def converse(stream):
    """Sends the challenge and reads until the answer to it."""
    stream.sendall(challenge())
    for _ in range(10):
        size = struct.unpack(">I", read_exactly(stream, 4))[0]
        if size > MAX_MESSAGE:
            raise ValueError(f"a message of {size} bytes is not Cast")
        found = verdict(read_exactly(stream, size))
        if found:
            return found
    raise ValueError("the receiver never answered the challenge")


def ask(host, port=PORT, timeout=8.0):
    """The receiver's verdict. Its TLS certificate is self-signed by design, so nothing is checked there."""
    context = ssl.SSLContext(ssl.PROTOCOL_TLS_CLIENT)
    context.check_hostname = False
    context.verify_mode = ssl.CERT_NONE
    with socket.create_connection((host, port), timeout=timeout) as plain:
        with context.wrap_socket(plain) as stream:
            return converse(stream)


def try_ask(host):
    """(verdict, None) or (None, why it could not be asked)."""
    try:
        return ask(host), None
    except (OSError, ValueError) as e:   # ssl.SSLError is an OSError
        return None, str(e) or type(e).__name__


def report(found, why):
    if found == SIGNED:
        print("The Cast receiver signs its answer: phones can trust this TV.")
        return 0
    if found:
        print("The Cast receiver answers but cannot sign" + (" (it sent an error)." if found == REFUSED else "."))
        print('Phones will say "Untrusted device". On Google\'s own devices this means that the setup wizard is off:')
        print("see docs/CHROMECAST.md, or run this again with --repair.")
        return 1
    print(f"Could not ask the Cast receiver on port {PORT}: {why}", file=sys.stderr)
    print(f"Is the TV on, on this network, and is {RECEIVER} switched on? docs/TROUBLESHOOTING.md has the case of a "
          "receiver that runs but cannot be found.", file=sys.stderr)
    return 2


# --- --repair ---

def wizard_owns_wifi(dev):
    """True, False, or None when the TV did not say."""
    owners = re.findall(r"cname=(\S*)", recovery.shell(dev, "dumpsys wifi"))
    return any("setupwraith" in owner for owner in owners) if owners else None


def repair(dev, host, tries=40, pause=3.0):
    found, _ = try_ask(host)
    if found == SIGNED:
        print("The receiver already signs its answers; nothing to repair.")
        return 0
    installed, disabled = recovery.query_packages(dev)
    if WIZARD not in installed or RECEIVER not in installed:
        print("This TV has no Google setup wizard or no Cast receiver, so this repair is not for it.", file=sys.stderr)
        return 2
    if RECEIVER in disabled:
        print(f"The Cast receiver is switched off. First: pm enable --user 0 {RECEIVER}", file=sys.stderr)
        return 2
    if WIZARD not in disabled:
        print("The setup wizard is on, so its absence is not the cause; nothing was changed.", file=sys.stderr)
        return 1
    if wizard_owns_wifi(dev) is not False:
        print("The setup wizard owns the saved Wi-Fi, or the TV did not say who does. Switching it off again could "
              "delete the network. Nothing was changed; see docs/CHROMECAST.md.", file=sys.stderr)
        return 2
    home = recovery.query_home(dev)
    signs = False
    try:
        recovery.shell(dev, f"pm enable --user 0 {WIZARD}")
        # A receiver that is only left running does not always look again; nothing starts it after a force stop.
        recovery.shell(dev, f"am force-stop {RECEIVER}")
        recovery.shell(dev, f"am start-foreground-service -n {RECEIVER_SERVICE}")
        for _ in range(tries):
            time.sleep(pause)
            if try_ask(host)[0] == SIGNED:
                signs = True
                break
    finally:
        # Left on, the wizard can take Home over and crash in a loop.
        recovery.shell(dev, f"pm disable-user --user 0 {WIZARD}")
    if WIZARD not in recovery.query_packages(dev)[1]:
        print(f"The setup wizard is still on. Switch it off: pm disable-user --user 0 {WIZARD}", file=sys.stderr)
        return 1
    if home and recovery.query_home(dev) != home:
        # Android forgets the chosen Home whenever the set of possible ones changes.
        recovery.shell(dev, f"cmd package set-home-activity --user 0 {home}")
        if recovery.query_home(dev) != home:
            print(f"Home is no longer {home}. Set it again before you leave the TV.", file=sys.stderr)
            return 1
    if signs and try_ask(host)[0] == SIGNED:
        print("Repaired: the receiver signs its answers until it stops, at the latest at the next restart.")
        return 0
    print("The receiver still does not sign. The setup wizard is off again; nothing else changed.", file=sys.stderr)
    return 1


def main():
    args = sys.argv[1:]
    if args in (["-h"], ["--help"]):
        print(__doc__)
        return 0
    if args not in ([], ["--repair"]):
        print("usage: cast.py [--repair | --help]", file=sys.stderr)
        return 2
    raw = os.environ.get("TV_HOST")
    if not raw:
        print("Set TV_HOST to your TV's IP address, e.g.  TV_HOST=192.168.1.50 tools/cast.py", file=sys.stderr)
        return 2
    host = raw[1:raw.index("]")] if raw.startswith("[") and "]" in raw else \
        raw.split(":")[0] if raw.count(":") == 1 else raw
    if not args:
        return report(*try_ask(host))
    try:
        dev = recovery.connect()
    except Exception as e:   # adb_shell's errors are plain Exceptions
        print(f"could not reach the TV over adb: {e}", file=sys.stderr)
        return 2
    try:
        return repair(dev, host)
    finally:
        dev.close()


if __name__ == "__main__":
    sys.exit(main())
