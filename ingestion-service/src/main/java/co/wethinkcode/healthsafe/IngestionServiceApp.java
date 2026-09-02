package co.wethinkcode.healthsafe;

import io.javalin.Javalin;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class IngestionServiceApp {

    public static void main(String[] args) {
        List<WardRecord> wards = loadWards();

        Javalin app = Javalin.create().start(7030);

        app.get("/health", ctx -> ctx.result("OK"));

        app.get("/wards", ctx -> ctx.json(wards));

        System.out.println("Loaded " + wards.size() + " cleaned ward records.");
    }

    private static List<WardRecord> loadWards() {
        try (InputStream in = IngestionServiceApp.class.getResourceAsStream("/wards-outdated.csv")) {
            if (in == null) {
                throw new IllegalStateException("wards-outdated.csv not found on classpath");
            }
            WardCsvCleaner cleaner = new WardCsvCleaner();
            return cleaner.clean(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new RuntimeException("Failed to load/clean wards-outdated.csv", e);
        }
    }
}
