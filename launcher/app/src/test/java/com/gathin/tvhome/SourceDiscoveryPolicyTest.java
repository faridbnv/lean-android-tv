package com.gathin.tvhome;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.net.*;

public class SourceDiscoveryPolicyTest {
    private static final String YOUTUBE = "com.google.android.youtube.tv", PRIME = "com.amazon.amazonvideo.livingroom", SPOTIFY = "com.spotify.tv.android";
    private static final List<String> SOURCES = Arrays.asList(YOUTUBE, PRIME, SPOTIFY);

    private static final String NEW = "tv.example.player";
    private ShelfPicker.Item item() { return new ShelfPicker.Item(NEW,"New show","example:show:1","","Recommended",false,0); }
    @Test public void newPublisherStartsOffAndWorksWhenEnabledWithoutAWhitelist() {
        Map<String,Integer> weights=new LinkedHashMap<>(); weights.put(YOUTUBE,2);
        assertTrue(ShelfPicker.pick(Arrays.asList(item()),Collections.emptyList(),Collections.emptyList(),weights,Collections.emptySet()).isEmpty());
        weights.put(NEW,1);
        List<ShelfPicker.Item> items=ShelfPicker.pick(Arrays.asList(item()),Collections.emptyList(),Collections.emptyList(),weights,Collections.emptySet());
        assertEquals(1,items.size());assertEquals(NEW,items.get(0).owner);
    }
    @Test public void sourceOrderIsStableForArbitraryPublishers() {
        Map<String,Integer> weights=new HashMap<>();weights.put("z.video.app",1);weights.put("a.video.app",1);weights.put(YOUTUBE,2);
        assertEquals(Arrays.asList(YOUTUBE,"a.video.app","z.video.app"),ShelfPicker.sourceOrder(weights));
    }
    @Test public void offNewPublisherDoesNotReturnThroughPinsOrRecents() {
        Map<String,Integer> weights=new HashMap<>();weights.put(NEW,0);
        assertTrue(ShelfPicker.pick(Arrays.asList(item()),Arrays.asList(item()),Arrays.asList(item()),weights,Collections.emptySet()).isEmpty());
    }
    @Test public void newImageHostsUseHttpsWithoutCredentialsOrLocalNames() throws Exception {
        assertTrue(SafeHttps.allowed(new URL("https://images.example.net/cover.jpg")));
        for(String value:Arrays.asList("http://images.example.net/a.jpg","https://user:pass@images.example.net/a.jpg","https://localhost/a.jpg","https://tv.local/a.jpg","https://router.lan/a.jpg","https://images.example.net:8443/a.jpg"))
            assertFalse(value,SafeHttps.allowed(new URL(value)));
    }
    @Test public void resolvedLocalAndPrivateImageAddressesAreRejected() throws Exception {
        for(byte[] value:new byte[][] {{127,0,0,1},{10,0,0,1},{(byte)192,(byte)168,1,1},{(byte)169,(byte)254,1,1},{100,64,0,1},{0,1,2,3}})
            assertFalse(SafeHttps.publicAddress(InetAddress.getByAddress(value)));
        assertTrue(SafeHttps.publicAddress(InetAddress.getByAddress(new byte[]{1,1,1,1})));
        byte[] local6=new byte[16];local6[0]=(byte)0xfc;local6[15]=1;
        assertFalse(SafeHttps.publicAddress(InetAddress.getByAddress(local6)));
    }
}
