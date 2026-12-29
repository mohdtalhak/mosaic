package com.mosaic.backend.common;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import java.util.TimeZone;

// "Today" must mean India's today, even when the server runs in UTC.
@Slf4j
@Configuration
public class TimeZoneConfig {

    @Value("${mosaic.timezone:Asia/Kolkata}")
    private String zone;

    @PostConstruct
    public void init() {
        TimeZone.setDefault(TimeZone.getTimeZone(zone));
        log.info("Server timezone set to {}", zone);
    }
}