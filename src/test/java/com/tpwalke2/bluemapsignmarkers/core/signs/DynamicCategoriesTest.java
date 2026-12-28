package com.tpwalke2.bluemapsignmarkers.core.signs;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DynamicCategoriesTest {
    private final SignLinesParser parser = new SignLinesParser(List.of(), true, true, List.of("Home", "Homes"));

    @Test void onlyExplicitTags() {
        for (String tag : List.of("[Home]", "[pin:Home]", "[Area:HOMES]", "[Farm]", "[Pin:]",
                "[pin:../x]", "[pin:<b>]", "[Volume:Mine] extra", "[POI]"))
            assertNull(parser.parse(new String[]{tag, "Label"}).prefix(), tag);
        assertNull(new SignLinesParser(List.of()).parse(new String[]{"[Pin:Farm]"}).prefix());
        assertNull(parser.parse(new String[]{"[Line:Road]"}).prefix());
        assertEquals("Farm", parser.parse(new String[]{"[Pin:Farm]", ":carrot:"}).label());
    }

    @Test void tokenPlacementAndNormalization() {
        var a = parser.parse(new String[]{"[Pin:My Farm]", ":RED_BED:", "Market", "Visit :apple:"});
        var b = parser.parse(new String[]{"", "[PIN:my  farm]", "Market :red_bed:", "Visit"});
        assertEquals(a, b);
        assertEquals("red_bed", a.icon());
        assertEquals("Market", a.label());
        assertEquals("Market\nVisit", a.detail());
        assertEquals("bmsm-category-my_farm", DynamicCategories.resolve(a.prefix()).layerId());
        assertEquals("pick", parser.parse(new String[]{"[Pin:X]", "Shop", "", ":pick:"}).icon());
        assertNull(parser.parse(new String[]{"[Line:Rail]", ":bread:"}).icon());
        assertTrue(parser.reserved(new String[]{" [HOME] "}));
    }

    @Test void ownerSeparationAndReservedSide() {
        for (String kind : List.of("Line", "Area", "Volume")) {
            String[] lines = {"[" + kind + ":District]", "Main"};
            var a = DynamicCategories.owned(parser.parse(lines), UUID.randomUUID().toString());
            var b = DynamicCategories.owned(parser.parse(lines), UUID.randomUUID().toString());
            assertNotEquals(a.prefix(), b.prefix());
            assertEquals(DynamicCategories.resolve(a.prefix()).layerId(), DynamicCategories.resolve(b.prefix()).layerId());
            var entry = new SignEntry(new SignEntryKey(0,1,2,"test"), "unknown", null, null, 10,
                    lines, new String[]{"[Home]"}, "BLACK", "BLACK");
            assertNull(SignEntryHelper.getPrefix(SignManager.reparseFromRawLines(entry, parser)));
        }
    }
}
