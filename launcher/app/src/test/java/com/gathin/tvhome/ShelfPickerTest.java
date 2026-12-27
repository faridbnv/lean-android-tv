package com.gathin.tvhome;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;

public class ShelfPickerTest {
    private static final String YOUTUBE = "com.google.android.youtube.tv", PRIME = "com.amazon.amazonvideo.livingroom", SPOTIFY = "com.spotify.tv.android";
    private static final List<String> SOURCES = Arrays.asList(YOUTUBE, PRIME, SPOTIFY);

    private ShelfPicker.Item item(String source, int id) { return new ShelfPicker.Item(source, "Title " + id, "item:" + id, "", "Recommended", false, 0); }
    private Map<String, Integer> weights() { Map<String, Integer> w = new LinkedHashMap<>(); for (String s : SOURCES) w.put(s, s.equals(YOUTUBE) ? 2 : 1); return w; }
    private List<ShelfPicker.Item> candidates() { List<ShelfPicker.Item> out = new ArrayList<>(); for (String s : SOURCES) for (int i = 0; i < 10; i++) out.add(item(s,i)); return out; }
    @Test public void defaultMixAndStableOrder() {
        List<ShelfPicker.Item> out = ShelfPicker.pick(candidates(), Collections.emptyList(), Collections.emptyList(), weights(), Collections.emptySet());
        assertEquals(6, out.size());
        assertEquals(3, out.stream().filter(i -> i.owner.equals(YOUTUBE)).count());
        assertEquals(2, out.stream().filter(i -> i.owner.equals(PRIME)).count());
        assertEquals(1, out.stream().filter(i -> i.owner.equals(SPOTIFY)).count());
        assertEquals(YOUTUBE, out.get(0).owner); assertEquals(PRIME, out.get(1).owner);
    }
    @Test public void pinsAndRecentDoNotDuplicate() {
        ShelfPicker.Item a=item(YOUTUBE,0), b=item(PRIME,0);
        List<ShelfPicker.Item> out=ShelfPicker.pick(candidates(), Arrays.asList(a,b), Arrays.asList(a,item(SPOTIFY,0)), weights(), Collections.emptySet());
        assertEquals(a.key(),out.get(0).key()); assertEquals(b.key(),out.get(1).key());
        assertEquals(SPOTIFY,out.get(2).owner);
        assertEquals(6,new HashSet<>(keys(out)).size());
    }
    @Test public void showMoreBringsThreeUnfinishedTitlesFromTheAppsOwnShare() {
        Map<String,Integer> w=weights(); w.put(SPOTIFY,2);
        List<ShelfPicker.Item> resume=new ArrayList<>(), videos=new ArrayList<>();
        for (int i=0;i<9;i++) { resume.add(item(SPOTIFY,i)); resume.add(item(PRIME,20+i)); }   // Prime Video is on "Show some"
        for (ShelfPicker.Item i:candidates()) if (!i.owner.equals(SPOTIFY)) videos.add(i);
        Set<String> hidden=Collections.singleton(item(SPOTIFY,1).key());
        List<ShelfPicker.Item> mix=ShelfPicker.withUnfinished(videos,resume,w,hidden);
        List<String> out=keys(ShelfPicker.pick(mix,Collections.emptyList(),resume,w,hidden,12));
        assertEquals(12,out.size()); assertEquals(12,new HashSet<>(out).size());
        assertEquals(item(SPOTIFY,0).key(),out.get(0));
        List<String> unfinished=new ArrayList<>(out); unfinished.retainAll(keys(resume));
        assertEquals(keys(Arrays.asList(item(SPOTIFY,0),item(SPOTIFY,2),item(SPOTIFY,3))),unfinished);
        w.put(SPOTIFY,1);
        assertEquals(videos,ShelfPicker.withUnfinished(videos,resume,w,hidden));
    }
    @Test public void offOverridesPinsAndRecents() {
        Map<String,Integer> w=weights(); w.put(YOUTUBE,0);
        List<ShelfPicker.Item> out=ShelfPicker.pick(candidates(), Arrays.asList(item(YOUTUBE,0)), Arrays.asList(item(YOUTUBE,1)),w,Collections.emptySet());
        assertEquals(6,out.size()); assertFalse(out.stream().anyMatch(i->i.owner.equals(YOUTUBE)));
    }
    @Test public void sparseFeedRedistributesWithoutInventingCards() {
        List<ShelfPicker.Item> items=new ArrayList<>(); items.add(item(YOUTUBE,0)); for(int i=0;i<8;i++) items.add(item(PRIME,i));
        List<ShelfPicker.Item> out=ShelfPicker.pick(items,Collections.emptyList(),Collections.emptyList(),weights(),Collections.emptySet());
        assertEquals(6,out.size()); assertEquals(1,out.stream().filter(i->i.owner.equals(YOUTUBE)).count());
        assertEquals(1,ShelfPicker.pick(items.subList(0,1),Collections.emptyList(),Collections.emptyList(),weights(),Collections.emptySet()).size());
    }
    @Test public void hiddenAndDuplicateTargetsAreFiltered() {
        List<ShelfPicker.Item> items=candidates(); items.add(items.get(0)); Set<String> hidden=new HashSet<>(); hidden.add(items.get(0).key());
        List<ShelfPicker.Item> out=ShelfPicker.pick(items,Collections.emptyList(),Collections.emptyList(),weights(),hidden);
        assertFalse(keys(out).contains(items.get(0).key())); assertEquals(6,new HashSet<>(keys(out)).size());
    }
    @Test public void allOffAndEmptyNeverLoop() {
        Map<String,Integer> w=weights(); for(String s:SOURCES)w.put(s,0);
        assertTrue(ShelfPicker.pick(candidates(),Collections.emptyList(),Collections.emptyList(),w,Collections.emptySet()).isEmpty());
        assertTrue(ShelfPicker.pick(Collections.emptyList(),Collections.emptyList(),Collections.emptyList(),weights(),Collections.emptySet()).isEmpty());
    }
    @Test public void onlyAVisibleDifferenceCountsAsAChange() {
        List<ShelfPicker.Item> a=candidates().subList(0,8), b=new ArrayList<>(a);
        assertTrue(ShelfPicker.same(a,b,0,8));
        b.set(6,item(PRIME,9));
        assertTrue(ShelfPicker.same(a,b,0,4)); assertFalse(ShelfPicker.same(a,b,4,8));
        b=new ArrayList<>(a); b.set(0,a.get(0).reason("Pinned")); assertFalse(ShelfPicker.same(a,b,0,4));
        assertFalse(ShelfPicker.same(a,a.subList(0,6),4,8)); assertTrue(ShelfPicker.same(a,a,8,12));
    }
    @Test public void theRowStaysOnItsItemWithinTheGroupAndFollowsOnlyTheOwnersOwnChange() {
        List<ShelfPicker.Item> list=candidates().subList(0,8);
        assertEquals(2,ShelfPicker.place(list,list.get(2).key(),0,4,false));   // moved within the group on screen
        assertEquals(1,ShelfPicker.place(list,list.get(6).key(),1,4,false));   // moved away: the place stays
        assertEquals(6,ShelfPicker.place(list,list.get(6).key(),1,4,true));
        assertEquals(7,ShelfPicker.place(list,"gone",9,4,false));
        assertEquals(0,ShelfPicker.place(Collections.emptyList(),"gone",3,4,true));
    }
    private List<String> keys(List<ShelfPicker.Item> items) { List<String> keys=new ArrayList<>(); for(ShelfPicker.Item i:items)keys.add(i.key()); return keys; }
}
