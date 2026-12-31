package com.tpwalke2.bluemapsignmarkers;

import com.tpwalke2.bluemapsignmarkers.core.signs.ItemIcons;
import com.tpwalke2.bluemapsignmarkers.core.signs.SignEntryKey;
import com.tpwalke2.bluemapsignmarkers.core.signs.SignManager;
import com.tpwalke2.bluemapsignmarkers.core.signs.SignManager.Listing;
import de.bluecolored.bluemap.api.BlueMapAPI;
import de.bluecolored.bluemap.api.BlueMapMap;
import de.bluecolored.bluemap.api.markers.*;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static net.kyori.adventure.text.Component.text;
import static net.kyori.adventure.text.format.NamedTextColor.*;

final class MarkerChat {
    private static final int SIZE = 5;
    private static final java.util.regex.Pattern TAG = java.util.regex.Pattern.compile("<[^>]*>");
    private static final java.util.regex.Pattern SPACES = java.util.regex.Pattern.compile("\\s+");
    private long revision = -1;
    private Object settings;
    private List<Listing> signs = List.of();
    record Key(String world, String layer, String id) {}
    record Hit(Listing sign, SignEntryKey location, String map, String detail, double distance) {}
    static double distance(SignEntryKey key, double x, double y, double z) {
        double dx = key.x()-x, dy = key.y()-y, dz = key.z()-z;
        return Math.sqrt(dx*dx + dy*dy + dz*dz);
    }

    record Query(String term, int page) {
        static Query parse(String[] args) {
            int end = args.length, page = 1;
            for (int i=1; i<end; i++) {
                if (!args[i].equalsIgnoreCase("--page")) continue;
                if (i!=end-2 || !args[i+1].matches("[1-9][0-9]{0,7}")) return null;
                page = Integer.parseInt(args[i+1]);
                end = i;
            }
            var term = String.join(" ",Arrays.copyOfRange(args,1,end)).strip();
            if (term.length()>160 || term.chars().anyMatch(Character::isISOControl)) return null;
            return new Query(term,page);
        }
    }

    static String plain(String html) {
        return SPACES.matcher(TAG.matcher(Objects.toString(html,"")).replaceAll(" ").replace("&lt;","<").replace("&gt;",">")
                .replace("&quot;","\"").replace("&#39;","'").replace("&amp;","&")).replaceAll(" ").strip();
    }

    static boolean matches(Listing sign, String detail, String[] words) {
        String type = switch (sign.kind()) {
            case "poi" -> "pin poi";
            case "line" -> "line route";
            case "shape" -> "area";
            default -> "volume";
        };
        var source = (sign.label()+" "+sign.category()+" "+type+" "+detail).toLowerCase(Locale.ROOT);
        for (String word : words) if (!source.contains(word)) return false;
        return true;
    }

    static boolean published(Listing sign, Marker marker) {
        if (marker==null || !marker.getLabel().equals(sign.label().replace("&","&amp;").replace("<","&lt;").replace(">","&gt;"))) return false;
        return switch (sign.kind()) {
            case "poi" -> marker instanceof POIMarker p && p.getStyleClasses().contains("bmsm-pin");
            case "line" -> marker instanceof LineMarker;
            case "shape" -> marker instanceof ShapeMarker;
            case "extrude" -> marker instanceof ExtrudeMarker;
            default -> false;
        };
    }

    private static List<BlueMapMap> maps(BlueMapAPI api, String key) {
        var id = NamespacedKey.fromString(key);
        var world = id==null ? null : Bukkit.getWorld(id);
        if (world==null || api==null) return List.of();
        return api.getWorld(world.getName()).map(w -> w.getMaps().stream()
                .sorted(Comparator.comparing(BlueMapMap::getId)).toList()).orElse(List.of());
    }

    private List<Hit> find(Player player, boolean mine, String term, BlueMapAPI api) {
        var config = SignManager.activeConfig();
        long now = SignManager.revision();
        if (now!=revision || config!=settings) {
            signs = SignManager.listings();
            revision = now;
            settings = config;
        }
        var origin = player==null ? null : player.getLocation();
        var owner = player==null ? "" : player.getUniqueId().toString();
        String filter = term.toLowerCase(Locale.ROOT);
        var words = SPACES.split(filter);
        var maps = new HashMap<String,List<BlueMapMap>>();
        var hits = new ArrayList<Hit>();
        var checked = new HashSet<Key>();
        for (var sign : signs) {
            var key = sign.key();
            String world = key.parentMap();
            if (mine) {
                if (!owner.equals(sign.owner()) || !sign.category().toLowerCase(Locale.ROOT).contains(filter)) continue;
            } else if (!checked.add(new Key(world,sign.layer(),sign.markerId()))) continue;
            String target = null, detail = "";
            for (var map : maps.computeIfAbsent(world,k -> maps(api,k))) {
                var layer = map.getMarkerSets().get(sign.layer());
                if (layer==null) continue;
                var marker = layer.getMarkers().get(sign.markerId());
                if (!published(sign,marker)) continue;
                // A route or area can cross a render mask. Use the published anchor
                // for search and reserve individual sign locations for their owner.
                if (!mine) {
                    var pos = marker.getPosition();
                    key = new SignEntryKey(pos.getFloorX(),pos.getFloorY(),pos.getFloorZ(),world);
                }
                target = map.getId();
                detail = plain(((DetailMarker)marker).getDetail());
                break;
            }
            if (!mine && (target==null || !matches(sign,detail,words))) continue;
            double distance = origin!=null && world.equals(origin.getWorld().getKey().toString())
                    ? distance(key,origin.getX(),origin.getY(),origin.getZ()) : Double.POSITIVE_INFINITY;
            hits.add(new Hit(sign,key,target,detail,distance));
        }
        hits.sort(Comparator.comparingDouble(Hit::distance).thenComparing(h -> h.sign.label())
                .thenComparing(h -> h.location.parentMap()).thenComparing(h -> h.sign.key().toString()));
        return hits;
    }

    static String usage(int used, int limit) {
        return used+"/"+(limit==0 ? "unlimited" : limit);
    }

    void show(CommandSender sender, String action, String[] args) {
        boolean mine = action.equals("list");
        Player player = sender instanceof Player p ? p : null;
        if (mine && player==null) { sender.sendMessage("Only players can list their signs."); return; }
        var query = Query.parse(args);
        if (query==null || !mine && query.term.isBlank()) {
            sender.sendMessage("/bmsignmarkers "+action+(mine ? " [category]" : " <term>")+" [--page <number>]");
            return;
        }
        var api = BlueMapAPI.getInstance().orElse(null);
        if (!mine && (api==null || ItemIcons.publishing() || !SignManager.publicationsSettled())) {
            sender.sendMessage("BlueMap is updating. Try again shortly."); return;
        }
        var hits = find(player,mine,query.term,api);
        int pages = Math.max(1,Math.ceilDiv(hits.size(),SIZE));
        if (query.page>pages) { sender.sendMessage("Choose a page from 1 to "+pages+"."); return; }
        sender.sendMessage(text(mine ? "Your map signs" : "Sign markers",GOLD)
                .append(text("  ·  "+hits.size()+"  ·  "+query.page+"/"+pages,GRAY)));
        var config = SignManager.activeConfig();
        boolean exempt = mine && player.hasPermission("bluemapsignmarkers.bypass.limits");
        if (mine) {
            var used = SignManager.usage(player.getUniqueId().toString());
            sender.sendMessage(text("Signs "+usage(used.signs(),exempt?0:config.maxMarkersPerPlayer())
                    +"  ·  Categories "+usage(used.categories(),exempt?0:config.maxDynamicCategoriesPerPlayer()),AQUA));
            if (exempt) sender.sendMessage(text("Limit bypass enabled",GRAY));
            else
                sender.sendMessage(text("Server categories "+usage(used.serverCategories(),config.maxDynamicCategories())
                    +"  ·  Points per shape "+(config.maxPointsPerShape()==0?"unlimited":config.maxPointsPerShape()),GRAY));
        }
        if (hits.isEmpty()) { sender.sendMessage(mine ? "No matching signs." : "No matching published markers."); return; }
        String url = ItemIcons.webSettings().url();
        int start = (query.page-1)*SIZE;
        for (var hit : hits.subList(start,Math.min(start+SIZE,hits.size()))) {
            var sign = hit.sign;
            var k = hit.location;
            var name = sign.label().isBlank() ? sign.category() : sign.label();
            String coords = k.parentMap()+" "+k.x()+", "+k.y()+", "+k.z();
            String extra = mine && sign.points()>0 ? "\nPoints "+usage(sign.points(),exempt?0:config.maxPointsPerShape()) : "";
            String detail = hit.detail;
            if (detail.equals(name)) detail = "";
            else if (detail.startsWith(name+" ")) detail = detail.substring(name.length()+1);
            var line = text(name.codePointCount(0,name.length())>34 ? name.substring(0,name.offsetByCodePoints(0,33))+"…" : name,WHITE)
                    .append(text("  "+sign.category(),AQUA))
                    .append(text("  "+(Double.isFinite(hit.distance)? Math.round(hit.distance)+"m":k.parentMap()),GRAY))
                    .hoverEvent(text(name+"\n"+coords+extra+(detail.isEmpty()?"":"\n"+detail)));
            if (hit.map==null) line = line.append(text("  Unmapped",YELLOW));
            else if (!url.isBlank()) line = line.clickEvent(ClickEvent.openUrl(URI.create(url).resolve("../")+"#"
                    +URLEncoder.encode(hit.map,StandardCharsets.UTF_8).replace("+","%20")+":"+k.x()+":"+k.y()+":"+k.z()+":85:0:0:0:0:flat"));
            sender.sendMessage(line);
        }
        String cmd = "/bmsignmarkers "+action+(query.term.isEmpty()?"":" "+query.term)+" --page ";
        var footer = text("");
        if (query.page>1) footer = footer.append(text("← Previous  ",GOLD).clickEvent(ClickEvent.runCommand(cmd+(query.page-1))));
        if (query.page<pages) footer = footer.append(text("Next →",GOLD).clickEvent(ClickEvent.runCommand(cmd+(query.page+1))));
        if (pages>1) sender.sendMessage(footer);
    }
}
