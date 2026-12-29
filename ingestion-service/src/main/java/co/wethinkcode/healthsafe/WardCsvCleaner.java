package co.wethinkcode.healthsafe;

import com.opencsv.CSVReader;
import com.opencsv.exceptions.CsvValidationException;

import java.io.IOException;
import java.io.Reader;
import java.util.*;

/**
 * Cleans {@code wards-outdated.csv}. Bad cells become null and are noted.
 * Duplicate wards keep the row with a valid bed count, else the later row.
 */
public class WardCsvCleaner {

    // Higher counts are treated as typos, such as a year
    private static final int MAX_PLAUSIBLE_BEDS = 200;

    private static final Set<String> PLACEHOLDER_VALUES = Set.of(
            "", "N/A", "NA", "TBD", "UNKNOWN", "-", "NAN", "NULL"
    );

    private static final Map<String, String> DEPARTMENT_ALIASES = Map.ofEntries(
            Map.entry("PEDIATRICS", "Paediatrics"),
            Map.entry("PAEDIATRICS", "Paediatrics"),
            Map.entry("CARDIOLOGY", "Cardiology"),
            Map.entry("ONCOLOGY", "Oncology"),
            Map.entry("RADIOLOGY", "Radiology"),
            Map.entry("MATERNITY", "Maternity"),
            Map.entry("ICU", "ICU")
    );

    public List<WardRecord> clean(Reader reader) throws IOException {
        Map<String, WardRecord> wards = new LinkedHashMap<>();
        try (CSVReader csv = new CSVReader(reader)) {
            csv.readNext(); // header
            String[] row;
            while ((row = csv.readNext()) != null) {
                WardRecord ward = toRecord(Arrays.copyOf(row, 4));
                String key = ward.wardId() != null ? ward.wardId() : "line-" + csv.getLinesRead();
                wards.merge(key, ward, WardCsvCleaner::merge);
            }
        } catch (CsvValidationException e) {
            throw new IOException("Invalid CSV", e);
        }
        return List.copyOf(wards.values());
    }

    static WardRecord merge(WardRecord earlier, WardRecord later) {
        boolean keepEarlier = earlier.bedsAvailable() != null && later.bedsAvailable() == null;
        WardRecord kept = keepEarlier ? earlier : later;
        List<String> notes = new ArrayList<>(kept.notes());
        notes.add("merged duplicate rows");
        return new WardRecord(kept.wardId(), kept.wing(), kept.department(), kept.bedsAvailable(), notes);
    }

    static WardRecord toRecord(String[] row) {
        List<String> notes = new ArrayList<>();

        String id = text(row[0]);
        if (id != null) {
            id = id.toUpperCase(Locale.ROOT);
        } else {
            notes.add("wardId missing");
        }

        String wing = titleCase(text(row[1]));
        if (wing == null) {
            notes.add("wing missing");
        }

        String department = department(row[2]);
        if (department == null) {
            notes.add("department missing");
        }

        Integer bedsAvailable = beds(row[3], notes);

        return new WardRecord(id, wing, department, bedsAvailable, notes);
    }

    static String text(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim().replaceAll("\\s+", " ");
        return PLACEHOLDER_VALUES.contains(value.toUpperCase(Locale.ROOT)) ? null : value;
    }

    static String titleCase(String value) {
        if (value == null) {
            return null;
        }
        StringBuilder result = new StringBuilder();
        for (String word : value.toLowerCase(Locale.ROOT).split(" ")) {
            if (!result.isEmpty()) {
                result.append(' ');
            }
            result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return result.toString();
    }

    static String department(String raw) {
        String value = text(raw);
        if (value == null) {
            return null;
        }
        return DEPARTMENT_ALIASES.getOrDefault(value.toUpperCase(Locale.ROOT), titleCase(value));
    }

    static Integer beds(String raw, List<String> notes) {
        String value = text(raw);
        if (value == null) {
            notes.add("bedsAvailable missing");
            return null;
        }
        try {
            int count = Integer.parseInt(value);
            if (count >= 0 && count <= MAX_PLAUSIBLE_BEDS) {
                return count;
            }
            notes.add("bedsAvailable out of range: " + value);
        } catch (NumberFormatException e) {
            notes.add("bedsAvailable not a number: " + value);
        }
        return null;
    }
}