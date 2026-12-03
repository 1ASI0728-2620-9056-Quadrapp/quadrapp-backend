package com.upc.quadrapp.parkingconfiguration.domain.model.valueobjects;

import com.upc.quadrapp.parkingconfiguration.domain.model.aggregates.ParkingLot;
import com.upc.quadrapp.parkingconfiguration.domain.model.entities.Access;
import com.upc.quadrapp.parkingconfiguration.domain.model.entities.Level;
import com.upc.quadrapp.parkingconfiguration.domain.model.entities.Space;
import com.upc.quadrapp.parkingconfiguration.domain.model.entities.Zone;

import java.util.List;

/**
 * The layout of a parking lot as the app draws it: its zones, levels and active spaces, and
 * its accesses, identified by the lot's layout version. It carries no space status, which
 * Occupancy delivers separately.
 */
public record ParkingLayout(ParkingLot parkingLot, List<ZoneLayout> zones, List<Access> accesses) {

    public ParkingLayout {
        zones = List.copyOf(zones);
        accesses = List.copyOf(accesses);
    }

    public int spaceCount() {
        return zones.stream().mapToInt(ZoneLayout::capacity).sum();
    }

    public record ZoneLayout(Zone zone, List<LevelLayout> levels) {

        public ZoneLayout {
            levels = List.copyOf(levels);
        }

        /** Active spaces of the zone. */
        public int capacity() {
            return levels.stream().mapToInt(level -> level.spaces().size()).sum();
        }
    }

    public record LevelLayout(Level level, List<Space> spaces) {

        public LevelLayout {
            spaces = List.copyOf(spaces);
        }
    }
}
