package com.tpwalke2.bluemapsignmarkers;

import com.tpwalke2.bluemapsignmarkers.core.signs.SignManager.Listing;
import com.tpwalke2.bluemapsignmarkers.core.signs.SignEntryKey;
import de.bluecolored.bluemap.api.markers.POIMarker;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MarkerChatTest {
    @Test void includesHeightWhenRankingNearbyMarkers() {
        var pin = new SignEntryKey(1,64,3,"minecraft:overworld");
        assertEquals(40,MarkerChat.distance(pin,1,104,3));
        assertEquals(5,MarkerChat.distance(pin,4,68,3));
    }

    @Test void publishedPinsSearchLabelCategoryAndVisibleText() {
        var pin = new Listing(new SignEntryKey(1,64,3,"minecraft:overworld"),"private-id","layer","Farm","A & B","poi","id",0);
        var builder = POIMarker.builder().label("A & B").position(1.,64.,3.);
        assertFalse(MarkerChat.published(pin,null));
        assertFalse(MarkerChat.published(pin,builder.build()));
        assertTrue(MarkerChat.published(pin,builder.styleClasses("bmsm-pin").build()));
        assertFalse(MarkerChat.published(pin,builder.label("Old").build()));
        var text = MarkerChat.plain("<span class='bmsm-detail'>Iron<br>and &lt;gold&gt;</span>");
        assertEquals("Iron and <gold>",text);
        assertTrue(MarkerChat.matches(pin,text,new String[]{"farm","iron","a & b"}));
        assertFalse(MarkerChat.matches(pin,text,new String[]{"private-id"}));
        assertFalse(MarkerChat.matches(pin,text,new String[]{"bmsm-detail"}));
    }
    @Test void actionAndPages() {
        assertEquals("search",BlueMapSignMarkersPlugin.action("search","iron","farm"));
        assertEquals("list",BlueMapSignMarkersPlugin.action("list","Farm"));
        assertEquals(new MarkerChat.Query("Iron Farm",2),MarkerChat.Query.parse(new String[]{"search","Iron","Farm","--page","2"}));
        assertNull(MarkerChat.Query.parse(new String[]{"list","--page","0"}));
        assertNull(MarkerChat.Query.parse(new String[]{"list","--page","1","extra"}));
        assertEquals("5/unlimited",MarkerChat.usage(5,0));
        assertEquals("2/3",MarkerChat.usage(2,3));
    }
}
