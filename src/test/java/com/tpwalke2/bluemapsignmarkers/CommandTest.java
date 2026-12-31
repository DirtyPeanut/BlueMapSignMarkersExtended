package com.tpwalke2.bluemapsignmarkers;

import org.junit.jupiter.api.Test;
import java.util.List;
import static com.tpwalke2.bluemapsignmarkers.BlueMapSignMarkersPlugin.suggestions;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static com.tpwalke2.bluemapsignmarkers.BlueMapSignMarkersPlugin.action;

class CommandTest {
    @Test void reloadWebRequiresBothWords() {
        assertEquals("help", action("HELP"));
        assertEquals("", action("help", "web"));
        assertEquals("icons", action());
        assertEquals("icons", action("icons"));
        assertEquals("status", action("status"));
        assertEquals("reload", action("reload"));
        assertEquals("reload web", action("Reload","WEB"));
        assertEquals("", action("web"));
        assertEquals("", action("reload web"));
        assertEquals("", action("reload","config"));
        assertEquals("", action("reload","web","extra"));
        assertEquals("", action("status","web"));
    }
    @Test void helpOnlyListsUsableCommands() {
        assertEquals(List.of("status"), List.copyOf(BlueMapSignMarkersPlugin.help(true, "bluemapsignmarkers.status"::equals).keySet()));
        assertEquals(List.of("reload", "reload web"), List.copyOf(BlueMapSignMarkersPlugin.help(true, "bluemapsignmarkers.reload"::equals).keySet()));
        assertEquals(List.of("icons"), List.copyOf(BlueMapSignMarkersPlugin.help(true, "bluemapsignmarkers.icons"::equals).keySet()));
        assertEquals(List.of(), List.copyOf(BlueMapSignMarkersPlugin.help(false, "bluemapsignmarkers.icons"::equals).keySet()));
        assertEquals(List.of(), List.copyOf(BlueMapSignMarkersPlugin.help(true, "bluemapsignmarkers.bypass.limits"::equals).keySet()));
    }

    @Test void lookupPermissionsAreIndependentOfCreationAndIcons() {
        assertEquals(List.of("help","search"),suggestions("",false,"bluemapsignmarkers.search"::equals));
        assertEquals(List.of("help","list"),suggestions("",false,"bluemapsignmarkers.list"::equals));
        assertEquals(List.of("help"),suggestions("",true,"bluemapsignmarkers.create"::equals));
    }

    @Test void retiredAdminPermissionGrantsNothing() {
        assertEquals(List.of("help"), suggestions("", true, "bluemapsignmarkers.admin"::equals));
        assertEquals(List.of("help", "status"), suggestions("", true, "bluemapsignmarkers.status"::equals));
        assertEquals(List.of("help", "reload"), suggestions("", true, "bluemapsignmarkers.reload"::equals));
    }

    @Test void disabledAndRestrictedActionsStayOutOfHelpAndSuggestions() {
        assertEquals(List.of("help","icons"), suggestions("",true,node -> node.endsWith(".icons")));
        assertEquals(List.of("help"), suggestions("",false,node -> node.endsWith(".icons")));
        assertEquals(List.of("help","search","list","status","reload"), suggestions("",false,node -> true));
        assertEquals(List.of("reload"), suggestions("RE",true,node -> node.endsWith(".reload")));
        assertEquals(List.of(), suggestions("web",true,node -> true));
    }
}
