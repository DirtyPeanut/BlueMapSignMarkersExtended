package com.tpwalke2.bluemapsignmarkers.journey;

import java.util.List;
import java.util.Collection;

public interface WaypointStore {
    record Point(String key, String name, String description, String dimension, int x, int y, int z, String icon, String group, String layer) {}
    record Existing(String guid, Point point) {}

    default boolean prepareGroups(Collection<Point> points) throws Exception { return false; }
    default boolean pruneGroups() throws Exception { return false; }
    List<Existing> owned() throws Exception;
    void create(Point point) throws Exception;
    void update(String guid, Point point) throws Exception;
    void remove(String guid) throws Exception;
    void broadcast() throws Exception;
}
