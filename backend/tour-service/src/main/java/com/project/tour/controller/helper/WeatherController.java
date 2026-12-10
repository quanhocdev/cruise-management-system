
package com.project.tour.controller.helper;

import com.project.tour.dto.weather.WeatherResponse;
import com.project.tour.exception.ForecastUnavailableException;
import com.project.tour.exception.WeatherApiException;
import com.project.tour.service.helper.weather.WeatherService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/public/weather")
public class WeatherController {

    private final WeatherService weatherService;

    public WeatherController(WeatherService weatherService) {
        this.weatherService = weatherService;
    }

    @GetMapping
    public ResponseEntity<?> getWeather(
            @RequestParam double latitude,
            @RequestParam double longitude,
            @RequestParam(required = false) LocalDate startDate,
            @RequestParam(required = false) LocalDate endDate) {

        try {
            WeatherResponse response = weatherService.getWeather(
                    latitude,
                    longitude,
                    startDate,
                    endDate);

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(
                    Map.of(
                            "code", "INVALID_REQUEST",
                            "message", ex.getMessage()));

        } catch (ForecastUnavailableException ex) {
            return ResponseEntity.status(
                    HttpStatus.UNPROCESSABLE_ENTITY).body(
                            Map.of(
                                    "code", "FORECAST_UNAVAILABLE",
                                    "message", ex.getMessage()));

        } catch (WeatherApiException ex) {
            return ResponseEntity.status(
                    HttpStatus.BAD_GATEWAY).body(
                            Map.of(
                                    "code", "WEATHER_PROVIDER_ERROR",
                                    "message", ex.getMessage()));
        }
    }
}
