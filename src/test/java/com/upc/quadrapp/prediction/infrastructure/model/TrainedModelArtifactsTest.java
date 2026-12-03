package com.upc.quadrapp.prediction.infrastructure.model;

import com.upc.quadrapp.prediction.domain.model.valueobjects.ModelPrediction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The production model trained by {@code tools/model/train.py} and committed in
 * {@code tools/model/out} loads through the same runner the backend uses: its metadata is valid
 * and every horizon (15, 30, 45 and 60 minutes) returns an occupancy in [0, 100] with its MAE.
 */
class TrainedModelArtifactsTest {

    private static final Path MODEL_DIRECTORY = Path.of("tools", "model", "out");
    private static final int[] HORIZONS = {15, 30, 45, 60};

    private OnnxModelRunner runner;

    @AfterEach
    void close() {
        if (runner != null) {
            runner.destroy();
        }
    }

    @Test
    void theCommittedMetadataIsValidAndNamesTheFourFeaturesAndHorizons() throws IOException {
        Path metadataFile = MODEL_DIRECTORY.resolve("model-v1.json");
        assertThat(MODEL_DIRECTORY.resolve("model-v1.onnx")).isRegularFile();
        assertThat(metadataFile).isRegularFile();

        OnnxModelRunner.ModelMetadata metadata = JsonMapper.builder().build()
                .readValue(Files.readAllBytes(metadataFile), OnnxModelRunner.ModelMetadata.class);
        metadata.validate();

        assertThat(metadata.version()).isEqualTo("v1");
        assertThat(metadata.features())
                .containsExactly("occupancy_pct", "minute_of_day", "day_of_week", "campus_event");
        assertThat(metadata.outputs()).containsOnlyKeys("15", "30", "45", "60");
        assertThat(metadata.maeByHorizon()).containsOnlyKeys("15", "30", "45", "60");
    }

    @Test
    void everyHorizonPredictsAnOccupancyBetween0And100() {
        runner = new OnnxModelRunner(MODEL_DIRECTORY.toString(), Duration.ZERO);

        for (Map<String, Double> features : List.of(
                features(60.0, 8 * 60, 2, 0.0),     // Tuesday 08:00, morning arrivals
                features(95.0, 12 * 60, 3, 1.0),    // Wednesday noon, full lot, campus event ahead
                features(2.0, 3 * 60, 7, 0.0),      // Sunday 03:00, empty lot
                features(100.0, 21 * 60, 5, 1.0)    // Friday 21:00, unusual full lot
        )) {
            ModelPrediction prediction = runner.predict(features).orElseThrow();

            assertThat(prediction.modelVersion()).isEqualTo("v1");
            for (int horizon : HORIZONS) {
                assertThat(prediction.expectedOccupancyPctByHorizon().get(horizon))
                        .as("horizon %d for %s", horizon, features)
                        .isBetween(0.0, 100.0);
                assertThat(prediction.meanAbsoluteErrorByHorizon().get(horizon)).isPositive();
            }
        }
    }

    @Test
    void itFollowsTheMorningArrivalPeakOfAWeekday() {
        runner = new OnnxModelRunner(MODEL_DIRECTORY.toString(), Duration.ZERO);

        ModelPrediction prediction = runner.predict(features(60.0, 8 * 60, 2, 0.0)).orElseThrow();

        assertThat(prediction.expectedOccupancyPctByHorizon().get(60)).isGreaterThan(65.0);
    }

    private static Map<String, Double> features(double occupancyPct, int minuteOfDay, int dayOfWeek,
                                                double campusEvent) {
        return Map.of(
                "occupancy_pct", occupancyPct,
                "minute_of_day", (double) minuteOfDay,
                "day_of_week", (double) dayOfWeek,
                "campus_event", campusEvent);
    }
}
