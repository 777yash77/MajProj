package com.playgrid.sport.api;

import com.playgrid.sport.domain.District;
import com.playgrid.sport.domain.Sport;
import com.playgrid.sport.domain.SportFormat;
import com.playgrid.sport.persistence.DistrictRepository;
import com.playgrid.sport.persistence.SportFormatRepository;
import com.playgrid.sport.persistence.SportRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class SportCatalogController {
    private final SportRepository sportRepo;
    private final SportFormatRepository formatRepo;
    private final DistrictRepository districtRepo;

    public SportCatalogController(SportRepository sportRepo, SportFormatRepository formatRepo, DistrictRepository districtRepo) {
        this.sportRepo = sportRepo;
        this.formatRepo = formatRepo;
        this.districtRepo = districtRepo;
    }

    private static final List<String> PRIMARY = List.of("CRICKET", "FOOTBALL", "VOLLEYBALL", "BASKETBALL", "TENNIS", "BADMINTON");

    @GetMapping("/sports")
    public List<SportDto> listSports() {
        return sportRepo.findAll().stream().filter(s -> s.isActive() && PRIMARY.contains(s.getCode()))
                .map(s -> new SportDto(s.getId(), s.getCode(), s.getName(), s.getDescription(), s.isActive()))
                .toList();
    }

    @GetMapping("/sports/formats")
    public List<SportFormatDto> listFormats(@RequestParam(required = false) UUID sportId) {
        List<SportFormat> rows = sportId != null ? formatRepo.findBySportId(sportId) : formatRepo.findAll();
        var sports = listSports().stream().collect(java.util.stream.Collectors.toMap(SportDto::id, s -> s));
        var seen = new java.util.HashSet<UUID>();
        return rows.stream().filter(f -> sports.containsKey(f.getSportId()))
                .sorted(java.util.Comparator.comparing(SportFormat::isPilotOperational).reversed().thenComparing(SportFormat::getCode))
                .filter(f -> !f.isTeamBased() || seen.add(f.getSportId()))
                .map(f -> SportFormatDto.from(f, sports.get(f.getSportId()))).toList();
    }

    @GetMapping("/districts")
    public List<DistrictDto> listDistricts() {
        return districtRepo.findAll().stream().map(DistrictDto::from).toList();
    }

    public record SportDto(UUID id, String code, String name, String description, boolean active) {}

    public record SportFormatDto(
            UUID id, UUID sportId, String code, String name, boolean teamBased,
            Integer teamSize, Integer minPlayersPerSide, Integer lineupLimit, int expectedDurationMin,
            String scoreType, boolean drawsAllowed, boolean supportsGoalkeeper,
            boolean rankedEligible, boolean pilotOperational
    ) {
        public static SportFormatDto from(SportFormat f, SportDto s) {
            if (f.isTeamBased()) return new SportFormatDto(f.getId(), s.id(), s.code(), s.name(), true,
                    null, null, null, f.getExpectedDurationMin(), f.getScoreType(), f.isDrawsAllowed(),
                    f.isSupportsGoalkeeper(), f.isRankedEligible(), f.isPilotOperational());
            return new SportFormatDto(f.getId(), f.getSportId(), f.getCode(), f.getName(), f.isTeamBased(),
                    f.getTeamSize(), f.getMinPlayersPerSide(), f.getLineupLimit(), f.getExpectedDurationMin(),
                    f.getScoreType(), f.isDrawsAllowed(), f.isSupportsGoalkeeper(), f.isRankedEligible(), f.isPilotOperational());
        }
    }

    public record DistrictDto(UUID id, String code, String name, String stateCode, String stateName, double centerLat, double centerLon) {
        public static DistrictDto from(District d) {
            return new DistrictDto(d.getId(), d.getCode(), d.getName(), d.getStateCode(), d.getStateName(), d.getCenterLat(), d.getCenterLon());
        }
    }
}
