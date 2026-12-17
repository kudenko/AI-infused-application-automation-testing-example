package com.demo.e2e.v2.judge;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Fetches real, current ground-truth weather data directly from Open-Meteo -
 * the same geocoding + forecast endpoints and parameters llm-agent-service's
 * weather_tool.py uses - so FaithfulnessJudgeTest can check the agent's
 * response against actual data instead of a self-referential check.
 */
@Component
public class OpenMeteoClient {

    private static final String GEOCODING_URL = "https://geocoding-api.open-meteo.com/v1/search";
    private static final String FORECAST_URL = "https://api.open-meteo.com/v1/forecast";

    private static final String CURRENT_PARAMS =
            "temperature_2m,apparent_temperature,relative_humidity_2m,precipitation,rain,snowfall,"
                    + "weather_code,cloud_cover,wind_speed_10m,wind_gusts_10m,is_day";
    private static final String DAILY_PARAMS =
            "temperature_2m_max,temperature_2m_min,precipitation_sum,weather_code,wind_speed_10m_max,uv_index_max";

    private final RestClient restClient;

    public OpenMeteoClient(RestClient.Builder builder) {
        this.restClient = builder.build();
    }

    /** Renders real current + today's forecast weather for a city as plain text,
     * directly usable as FactCheckingEvaluator's ground-truth context. */
    public String fetchGroundTruthWeatherText(String city) {
        JsonNode geocoding = restClient.get()
                .uri(GEOCODING_URL + "?name={city}&count=1&language=en&format=json", city)
                .retrieve()
                .body(JsonNode.class);

        JsonNode results = geocoding.path("results");
        if (!results.isArray() || results.isEmpty()) {
            throw new IllegalStateException("Open-Meteo geocoding returned no results for city: " + city);
        }
        JsonNode location = results.get(0);
        double latitude = location.path("latitude").asDouble();
        double longitude = location.path("longitude").asDouble();
        String resolvedName = location.path("name").asText(city);
        String country = location.path("country").asText("Unknown");

        JsonNode forecast = restClient.get()
                .uri(FORECAST_URL + "?latitude={lat}&longitude={lon}&current={current}&daily={daily}"
                                + "&forecast_days=1&timezone=auto",
                        latitude, longitude, CURRENT_PARAMS, DAILY_PARAMS)
                .retrieve()
                .body(JsonNode.class);

        return renderGroundTruth(resolvedName, country, forecast);
    }

    private String renderGroundTruth(String name, String country, JsonNode forecast) {
        JsonNode current = forecast.path("current");
        JsonNode daily = forecast.path("daily");

        return """
                Real measured weather for %s, %s (source: Open-Meteo):
                Current temperature: %s C (feels like %s C)
                Current precipitation: %s mm, rain: %s mm, snowfall: %s cm
                Current wind speed: %s km/h, gusts: %s km/h
                Current cloud cover: %s%%, humidity: %s%%
                Today's forecast high/low: %s/%s C
                Today's max UV index: %s
                """.formatted(
                name, country,
                current.path("temperature_2m").asText("unknown"),
                current.path("apparent_temperature").asText("unknown"),
                current.path("precipitation").asText("0"),
                current.path("rain").asText("0"),
                current.path("snowfall").asText("0"),
                current.path("wind_speed_10m").asText("unknown"),
                current.path("wind_gusts_10m").asText("unknown"),
                current.path("cloud_cover").asText("unknown"),
                current.path("relative_humidity_2m").asText("unknown"),
                daily.path("temperature_2m_max").path(0).asText("unknown"),
                daily.path("temperature_2m_min").path(0).asText("unknown"),
                daily.path("uv_index_max").path(0).asText("unknown")
        );
    }
}
