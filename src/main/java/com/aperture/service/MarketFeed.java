package com.aperture.service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class MarketFeed {
    private final PortfolioService service;
    private final boolean enabled;
    public MarketFeed(PortfolioService service, @Value("${aperture.feed-enabled}") boolean enabled) {this.service=service;this.enabled=enabled;}
    @Scheduled(fixedDelayString="${aperture.tick-ms}",initialDelayString="${aperture.tick-ms}")
    public void advance(){if(enabled)service.tick();}
}
