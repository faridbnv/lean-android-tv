"""tools/cast.py: the Cast receiver's answer, and the order in which --repair touches the TV.

No network and no TV: the receiver is one end of a socket pair, the TV a small stand-in for recovery.py's calls.
"""
import contextlib
import io
from pathlib import Path
import socket
import struct
import sys
import unittest
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import cast  # noqa: E402

HOME = "com.gathin.tvhome/.MainActivity"


def message(payload, namespace=cast.AUTH_NAMESPACE):
    return cast.field(1, 0) + cast.field(4, namespace) + cast.field(5, 1) + cast.field(7, payload)


def response(signature=b"s" * 256, certificate=b"c" * 900):
    return message(cast.field(2, cast.field(1, signature) + cast.field(2, certificate)))


ERROR = message(cast.field(3, cast.field(1, 0)))


def framed(body):
    return struct.pack(">I", len(body)) + body


class Answer(unittest.TestCase):
    def answer(self, *bodies, raw=b""):
        here, there = socket.socketpair()
        with here, there:
            here.settimeout(2)
            there.sendall(b"".join(map(framed, bodies)) + raw)
            there.shutdown(socket.SHUT_WR)
            return cast.converse(here)

    def test_signed(self):
        self.assertEqual(cast.SIGNED, self.answer(response()))

    def test_without_credentials(self):
        self.assertEqual(cast.UNSIGNED, self.answer(response(signature=b"")))
        self.assertEqual(cast.UNSIGNED, self.answer(response(certificate=b"")))
        self.assertEqual(cast.REFUSED, self.answer(ERROR))

    def test_other_messages_are_skipped(self):
        other = message(b"\x08\x01", "urn:x-cast:com.google.cast.tp.heartbeat")
        self.assertEqual(cast.SIGNED, self.answer(other, response()))

    def test_not_a_receiver(self):
        for raw in (b"HTTP/1.1 400 Bad", b"\x00\x00\x00\x05\x0a", b""):
            with self.subTest(raw=raw), self.assertRaises((ValueError, ConnectionError)):
                self.answer(raw=raw)

    def test_the_question(self):
        sent = cast.challenge()
        self.assertEqual(len(sent) - 4, struct.unpack(">I", sent[:4])[0])
        outer = cast.fields(sent[4:])
        self.assertEqual(cast.AUTH_NAMESPACE.encode(), outer[4])
        self.assertEqual({1: b""}, cast.fields(outer[7]))


class FakeTv:
    def __init__(self, disabled=(cast.WIZARD,), wifi="cname=android.uid.system:1000", heals=True, drops_home=False):
        self.installed = {cast.WIZARD, cast.RECEIVER}
        self.disabled = set(disabled)
        self.wifi, self.heals, self.drops_home = wifi, heals, drops_home
        self.home, self.signs, self.sent = HOME, False, []

    def shell(self, _dev, command):
        if command == "dumpsys wifi":
            return self.wifi
        self.sent.append(command)
        if command.startswith("pm enable"):
            self.disabled.discard(command.split()[-1])
        elif command.startswith("pm disable-user"):
            self.disabled.add(command.split()[-1])
            if self.drops_home:
                self.home = "android/com.android.internal.app.ResolverActivity"
        elif command.startswith("am start-foreground-service"):
            self.signs = self.heals and cast.WIZARD not in self.disabled
        elif "set-home-activity" in command:
            self.home = command.split()[-1]
        return ""

    def repair(self):
        with mock.patch.object(cast.recovery, "shell", self.shell), \
                mock.patch.object(cast.recovery, "query_packages", lambda _d: (self.installed, self.disabled)), \
                mock.patch.object(cast.recovery, "query_home", lambda _d: self.home), \
                mock.patch.object(cast, "try_ask", lambda _h: (cast.SIGNED if self.signs else cast.UNSIGNED, None)), \
                contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO()):
            return cast.repair(None, "192.168.1.50", tries=2, pause=0)


class Repair(unittest.TestCase):
    def test_loads_the_credentials_and_leaves_the_wizard_off(self):
        tv = FakeTv()
        self.assertEqual(0, tv.repair())
        self.assertIn(cast.WIZARD, tv.disabled)
        self.assertEqual(f"pm enable --user 0 {cast.WIZARD}", tv.sent[0])

    def test_puts_home_back(self):
        tv = FakeTv(drops_home=True)
        self.assertEqual(0, tv.repair())
        self.assertEqual(HOME, tv.home)

    def test_a_failed_repair_still_leaves_the_wizard_off(self):
        tv = FakeTv(heals=False)
        self.assertEqual(1, tv.repair())
        self.assertIn(cast.WIZARD, tv.disabled)

    def test_an_interrupted_repair_still_leaves_the_wizard_off(self):
        tv = FakeTv(heals=False)
        with mock.patch.object(cast.time, "sleep", side_effect=KeyboardInterrupt), self.assertRaises(KeyboardInterrupt):
            tv.repair()
        self.assertIn(cast.WIZARD, tv.disabled)

    def test_nothing_is_touched_when_it_is_not_safe_or_not_needed(self):
        for tv, code in ((FakeTv(wifi="cname=com.google.android.tungsten.setupwraith"), 2), (FakeTv(wifi=""), 2),
                         (FakeTv(disabled=()), 1), (FakeTv(disabled=(cast.WIZARD, cast.RECEIVER)), 2)):
            with self.subTest(code=code, wifi=tv.wifi):
                self.assertEqual(code, tv.repair())
                self.assertEqual([], tv.sent)
        working = FakeTv()
        working.signs = True
        self.assertEqual(0, working.repair())
        self.assertEqual([], working.sent)


if __name__ == "__main__":
    unittest.main()
