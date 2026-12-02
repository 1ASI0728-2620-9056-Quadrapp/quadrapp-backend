package com.upc.quadrapp.platform.application;

import com.upc.quadrapp.iam.interfaces.acl.IamContextFacade;
import com.upc.quadrapp.iam.interfaces.acl.IamContextFacade.InstitutionView;
import com.upc.quadrapp.occupancy.interfaces.acl.OccupancyContextFacade;
import com.upc.quadrapp.parkingconfiguration.interfaces.acl.ParkingConfigurationContextFacade;
import com.upc.quadrapp.parkingconfiguration.interfaces.acl.ParkingConfigurationContextFacade.ParkingLotSummaryView;
import com.upc.quadrapp.parkingconfiguration.interfaces.acl.ParkingSensingConfigurationFacade;
import com.upc.quadrapp.parkingsensing.interfaces.acl.ParkingSensingContextFacade;
import com.upc.quadrapp.parkingsensing.interfaces.acl.ParkingSensingContextFacade.InventoryDeviceView;
import com.upc.quadrapp.platform.application.PlatformOverview.Counts;
import com.upc.quadrapp.platform.application.PlatformOverview.DeviceCounts;
import com.upc.quadrapp.platform.application.PlatformOverview.InstitutionRow;
import com.upc.quadrapp.platform.application.PlatformOverview.LotRow;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Views of the whole platform for Integra Labs (role PLATFORM_ADMIN). It is not a bounded context:
 * it owns no data and composes the facades. Every method starts by reading the institutions from
 * IAM, which refuses any other role.
 */
@Service
public class PlatformQueryService {

    static final int MAX_PAGE_SIZE = 100;

    private final IamContextFacade iam;
    private final ParkingConfigurationContextFacade configuration;
    private final ParkingSensingConfigurationFacade layout;
    private final OccupancyContextFacade occupancy;
    private final ParkingSensingContextFacade sensing;
    private final Clock clock;

    public PlatformQueryService(IamContextFacade iam, ParkingConfigurationContextFacade configuration,
                                ParkingSensingConfigurationFacade layout, OccupancyContextFacade occupancy,
                                ParkingSensingContextFacade sensing, @Qualifier("parkingSensingClock") Clock clock) {
        this.iam = iam;
        this.configuration = configuration;
        this.layout = layout;
        this.occupancy = occupancy;
        this.sensing = sensing;
        this.clock = clock;
    }

    public PlatformOverview overview() {
        List<InstitutionView> institutions = iam.institutionsOfThePlatform();
        List<InventoryDeviceView> devices = sensing.inventory();
        Map<Long, List<ParkingLotSummaryView>> lots = configuration.allParkingLots().stream()
                .collect(Collectors.groupingBy(ParkingLotSummaryView::institutionId));

        List<InstitutionRow> rows = institutions.stream()
                .map(institution -> row(institution, lots.getOrDefault(institution.id(), List.of()), devices))
                .toList();

        Map<Long, String> names = institutions.stream()
                .collect(Collectors.toMap(InstitutionView::id, InstitutionView::name));
        Map<Long, String> lotNames = lots.values().stream().flatMap(List::stream)
                .collect(Collectors.toMap(ParkingLotSummaryView::id, ParkingLotSummaryView::name));
        List<PlatformOverview.Alert> alerts = devices.stream()
                .filter(device -> "UNREACHABLE".equals(device.status()))
                .sorted(Comparator.comparing((InventoryDeviceView device) -> !"GATEWAY".equals(device.type()))
                        .thenComparing(InventoryDeviceView::id))
                .map(device -> new PlatformOverview.Alert(device.id(), device.hardwareId(), device.type(),
                        device.institutionId(), names.get(device.institutionId()),
                        device.parkingLotId(), lotNames.get(device.parkingLotId()), device.lastSeenAt()))
                .toList();

        return new PlatformOverview(clock.instant(), rows.size(),
                rows.stream().filter(row -> "ACTIVE".equals(row.status())).count(),
                rows.stream().filter(row -> "ONBOARDING".equals(row.status())).count(),
                rows.stream().mapToLong(row -> row.parkingLots().size()).sum(),
                rows.stream().map(InstitutionRow::occupancy).reduce(Counts.NONE, Counts::plus),
                DeviceCounts.of(devices), alerts, rows);
    }

    public Optional<InstitutionRow> institution(Long institutionId) {
        return iam.institutionsOfThePlatform().stream()
                .filter(institution -> institution.id().equals(institutionId))
                .findFirst()
                .map(institution -> row(institution, configuration.allParkingLots().stream()
                        .filter(lot -> lot.institutionId().equals(institutionId)).toList(), sensing.inventory()));
    }

    public DevicePage devices(DeviceFilter filter, int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("page must be 0 or more and size between 1 and " + MAX_PAGE_SIZE + ".");
        }
        Map<Long, String> institutions = iam.institutionsOfThePlatform().stream()
                .collect(Collectors.toMap(InstitutionView::id, InstitutionView::name));
        Map<Long, String> lots = configuration.allParkingLots().stream()
                .collect(Collectors.toMap(ParkingLotSummaryView::id, ParkingLotSummaryView::name));
        List<InventoryDeviceView> found = sensing.inventory().stream()
                .filter(filter::accepts)
                .sorted(Comparator.comparing(InventoryDeviceView::id))
                .toList();

        Map<Long, Map<Long, String>> spaces = new HashMap<>();
        Map<Long, Map<Long, String>> accesses = new HashMap<>();
        List<DevicePage.Item> items = found.stream()
                .skip((long) page * size)
                .limit(size)
                .map(device -> new DevicePage.Item(device.id(), device.hardwareId(), device.type(), device.status(),
                        device.institutionId(), institutions.get(device.institutionId()),
                        device.parkingLotId(), lots.get(device.parkingLotId()), device.gatewayId(),
                        device.spaceId(), label(spaces, device.parkingLotId(), device.spaceId(), layout::spaceLabelsOf),
                        device.accessId(), label(accesses, device.parkingLotId(), device.accessId(),
                                configuration::accessNamesOf),
                        device.batteryPct(), device.firmwareVersion(), device.lastSeenAt(), device.registeredAt()))
                .toList();
        return new DevicePage(clock.instant(), page, size, found.size(), DeviceCounts.of(found), items);
    }

    private InstitutionRow row(InstitutionView institution, List<ParkingLotSummaryView> lots,
                               List<InventoryDeviceView> devices) {
        List<LotRow> lotRows = lots.stream()
                .map(lot -> new LotRow(lot.id(), lot.name(), lot.active(), countsOf(lot.id()),
                        DeviceCounts.of(devices.stream().filter(device -> lot.id().equals(device.parkingLotId())).toList())))
                .toList();
        return new InstitutionRow(institution.id(), institution.name(), institution.status(),
                lotRows.stream().map(LotRow::occupancy).reduce(Counts.NONE, Counts::plus),
                DeviceCounts.of(devices.stream().filter(device -> institution.id().equals(device.institutionId())).toList()),
                lotRows);
    }

    private Counts countsOf(Long parkingLotId) {
        var view = occupancy.currentOccupancyForInternalUse(parkingLotId);
        return new Counts(view.totalSpaces(), view.freeCount(), view.occupiedCount(), view.unknownCount());
    }

    private static String label(Map<Long, Map<Long, String>> cache, Long lotId, Long id,
                                Function<Long, Map<Long, String>> loader) {
        return id == null ? null : cache.computeIfAbsent(lotId, loader).get(id);
    }

    /** A null field does not filter. */
    public record DeviceFilter(Long institutionId, Long parkingLotId, String type, String status, String search) {

        boolean accepts(InventoryDeviceView device) {
            return (institutionId == null || institutionId.equals(device.institutionId()))
                    && (parkingLotId == null || parkingLotId.equals(device.parkingLotId()))
                    && (type == null || type.equals(device.type()))
                    && (status == null || status.equals(device.status()))
                    && (search == null || device.hardwareId().toLowerCase(Locale.ROOT)
                            .contains(search.trim().toLowerCase(Locale.ROOT)));
        }
    }
}
