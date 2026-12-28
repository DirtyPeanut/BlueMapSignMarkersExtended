package com.tpwalke2.bluemapsignmarkers.journey;

import java.util.List;

public interface WaypointStore {
    record Point(String key, String name, String description, String dimension, int x, int y, int z, String icon) {
        public Point(String key, String name, String description, String dimension, int x, int y, int z) {
            this(key, name, description, dimension, x, y, z, null);
        }
    }
    record Existing(String guid, Point point) {}

    List<Existing> owned() throws Exception;
    void create(Point point) throws Exception;
    void update(String guid, Point point) throws Exception;
    void remove(String guid) throws Exception;
    void broadcast() throws Exception;
}
