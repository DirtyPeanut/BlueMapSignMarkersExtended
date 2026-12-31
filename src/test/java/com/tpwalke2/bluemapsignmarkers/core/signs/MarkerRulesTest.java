package com.tpwalke2.bluemapsignmarkers.core.signs;

import com.tpwalke2.bluemapsignmarkers.config.models.BMSMConfigV2;
import com.tpwalke2.bluemapsignmarkers.core.markers.MarkerGroupType;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.function.Predicate;
import static org.junit.jupiter.api.Assertions.*;

class MarkerRulesTest {
    private final MarkerRules rules = new MarkerRules();
    private BMSMConfigV2 config = new BMSMConfigV2();
    private static final String A = "00000000-0000-0000-0000-000000000001", B = "00000000-0000-0000-0000-000000000002";
    private static final Predicate<String> USER = n -> !Set.of("edit.others","status","bypass.limits").contains(n);
    private static SignEntryKey key(int x) { return new SignEntryKey(x, 64, 0, "world"); }

    private static MarkerRules.Slot point(int x, String owner, String tag, String label) {
        var raw = new SignEntry(key(x), owner, null, null, 1,
                new String[]{""}, new String[]{tag,label}, "BLACK", "BLACK");
        var parser = new SignLinesParser(List.of(), true, true, List.of());
        return MarkerRules.slot(SignManager.reparseFromRawLines(raw, parser), Map.of());
    }
    private static MarkerRules.Slot pin(String owner, String name) {
        return point(1, owner, "[Pin:" + name + "]", "A");
    }
    private String add(int x, MarkerRules.Slot slot) {
        return rules.reserve(key(x), slot.owner(), slot, USER, config);
    }

    @Test void usageTracksOwnershipCategoriesAndIncompleteShapes() {
        assertNull(add(1,pin(A,"Farm")));
        assertNull(add(2,pin(A,"Farm")));
        assertNull(add(3,point(3,B,"[Line:Road]","Main")));
        assertEquals(new SignManager.Usage(2,1,2),rules.usage(A));
        assertEquals(1,rules.points(key(3)));
        assertNull(add(4,point(4,B,"[Line:Road]","Main")));
        assertEquals(2,rules.points(key(3)));
        rules.put(key(1),null);
        rules.put(key(2),null);
        assertEquals(new SignManager.Usage(0,0,1),rules.usage(A));
        assertEquals(new SignManager.Usage(2,1,1),rules.usage(B));
    }

    @Test void generalAndTypePermissionsAreIndependent() {
        for (String kind : List.of("Pin","Line","Area","Volume")) {
            var slot = point(1,A,"[" + kind + ":Farm]","Barn");
            for (String node : List.of("create", "create." + kind.toLowerCase(Locale.ROOT)))
                assertNotNull(rules.reserve(key(1), A, slot, n -> !n.equals(node), config));
        }
        var icon = point(1,A,"[Pin:Farm]",":carrot:");
        assertNotNull(rules.reserve(key(1),A,icon,n -> !n.equals("icons"), config));
        assertNull(add(1,icon));
    }

    @Test void joinExistingCategoryAcrossKindsButCannotCreateOne() {
        var join = USER.and(n -> !n.equals("create.category"));
        assertNotNull(rules.reserve(key(1), A, pin(A,"Farm"), join, config));
        assertNull(add(1,pin(A,"Farm")));
        assertNull(rules.reserve(key(2), B, point(2,B,"[Area:fArm]","Crops"), join, config));
        rules.put(key(1),null);
        rules.put(key(2),null);
        assertNotNull(rules.reserve(key(3), A, pin(A,"Farm"), join, config));
    }

    @Test void limitsCoverPendingEditsReplacementsAndRemoval() {
        config = config.withLimits(1,0,0,0);
        assertNull(add(1,pin(A,"one")));
        assertNotNull(add(2,pin(A,"two")));
        assertNull(add(1,pin(A,"two")));
        assertNull(add(2,pin(B,"two")));
        assertNull(rules.reserve(key(1), A, null, n -> false, config));
        assertNotNull(add(3,pin(A,"one")));
        rules.put(key(1), null);
        assertNull(add(3,pin(A,"one")));
        assertNull(rules.reserve(key(4),A,pin(A,"two"),n -> true,config));
    }

    @Test void statusAndLimitBypassAreIndependent() {
        config = config.withLimits(1,1,1,0);
        assertNull(add(1,pin(A,"one")));
        var status = USER.or("status"::equals);
        var bypass = USER.or("bypass.limits"::equals);
        assertNotNull(rules.reserve(key(2),A,pin(A,"two"),status,config));
        assertNull(rules.reserve(key(2),A,pin(A,"two"),bypass,config));
        assertNotNull(rules.reserve(key(1),B,null,bypass,config));
        assertNotNull(rules.reserve(key(3),A,pin(A,"three"),bypass.and(n -> !n.equals("create")),config));
    }

    @Test void globalLimitAndPersonalMembership() {
        config = config.withLimits(0,2,1,0);
        assertNull(add(1,pin(A,"Town  Hall")));
        assertNull(add(2,pin(A,"town hall")));
        assertNull(add(3,pin(B,"Farm")));
        assertNotNull(add(4,pin(A,"Farm")));
        assertNotNull(add(4,pin("C","Mine")));
        assertNotNull(add(1,pin(A,"Rail")));
        rules.put(key(2),null);
        assertNull(add(1,pin(A,"Rail")));
        assertNull(add(4,pin("C","Rail")));
    }

    @Test void pointLimitUsesWorldTypeOwnerAndName() {
        config = config.withLimits(0,0,0,1);
        for (String kind : List.of("Line","Area","Volume")) {
            String tag = "[" + kind + ":Places]";
            int x = kind.length() * 100 + kind.charAt(0);
            assertNull(add(x,point(x,A,tag,"Park")));
            assertNotNull(add(x+1,point(x+1,A,tag,"Park")));
            assertNull(add(x+1,point(x+1,A,tag,"Garden")));
            assertNull(add(x+2,point(x+2,B,tag,"Park")));
            assertNull(add(x,point(x,A,tag,"Park")));
        }
        var fixed = new MarkerRules.Slot(A,null,new MarkerRules.Shape("a","[rail]","Red"),MarkerGroupType.LINE,false);
        assertNull(add(1,fixed));
        assertNotNull(add(2,new MarkerRules.Slot(B,null,fixed.shape(),fixed.type(),false)));
        assertNull(add(2,new MarkerRules.Slot(B,null,new MarkerRules.Shape("b","[rail]","Red"),fixed.type(),false)));
    }

    @Test void editingAnotherPlayersSignRequiresExplicitPermissionEvenForRemoval() {
        assertNull(add(1,pin(A,"Farm")));
        assertNotNull(rules.reserve(key(1),B,null,USER,config));
        assertNotNull(rules.reserve(key(1),B,pin(B,"Rail"),USER,config));
        assertNull(rules.reserve(key(1),B,pin(A,"Rail"),n -> true,config));
        assertNotNull(rules.reserve(key(1),B,null,USER,config));
    }

    @Test void fixedMarkerOwnershipSurvivesAnAdminEdit() {
        var original = new SignEntry(key(1), A, null, null, 1,new String[]{"[poi]"},new String[]{""},
                "BLACK","BLACK",UUID.randomUUID().toString());
        var edited = original.identity(B, 2, null);
        assertEquals(A,SignIdentity.resolve(edited,original,SignIdentity.encode(original),false).playerId());
    }
}
