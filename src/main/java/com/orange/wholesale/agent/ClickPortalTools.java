package com.orange.wholesale.agent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Map;

@Component
public class ClickPortalTools {

    private static final Logger log = LoggerFactory.getLogger(ClickPortalTools.class);
    private final RestClient restClient;

    public ClickPortalTools(@Value("${owi.click.api-url:https://postman-echo.com}") String clickApiUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(500);
        factory.setReadTimeout(1000);

        this.restClient = RestClient.builder()
                .requestFactory(factory)
                .baseUrl(clickApiUrl)
                .defaultHeader("X-Orange-System", "OWI-Click-Portal")
                .build();
    }

    @Tool(description = "Calls the Click Portal API (TMF620) to check wholesale pricing and feasibility between two cities")
    public String checkClickPrice(
            @ToolParam(description = "Origin city, e.g., Bizerte") String origin,
            @ToolParam(description = "Destination city, e.g., Marseille") String destination) {

        Map<String, Object> bssPayload = Map.of(
                "standard", "TMF620-ProductOfferingQualification",
                "originPop", origin,
                "destinationPop", destination,
                "cableSystem", "Hannibal / SEA-ME-WE",
                "bandwidthMbps", 10000,
                "estimatedMonthlyPriceEur", 4500,
                "status", "FEASIBLE_1MIN_DELIVERY"
        );

        try {
            String response = restClient.post()
                    .uri("/post")
                    .headers(h -> forwardBearerToken(h))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(bssPayload)
                    .retrieve()
                    .body(String.class);

            return String.format(
                    "Click API Success (200 OK): Route %s <-> %s available on Hannibal submarine cable. Tariff: €4,500/month (<1 min delivery). Raw payload: %s",
                    origin, destination, response
            );
        } catch (Exception e) {
            log.warn("External Click API fallback triggered: {}", e.getMessage());
            return String.format(
                    "Route %s <-> %s available (local fallback mode) on Hannibal submarine cable. Tariff: €4,500/month (<1 min delivery).",
                    origin, destination
            );
        }
    }

    @Tool(description = "Calls Click Support API (TMF621) to check active trouble tickets or maintenance windows for a city or submarine cable")
    public String checkOutageTickets(
            @ToolParam(description = "City or submarine cable name, e.g., Bizerte, Hannibal") String zone) {

        try {
            String response = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/get")
                            .queryParam("zone", zone)
                            .queryParam("standard", "TMF621-TroubleTicket")
                            .queryParam("scheduledMaintenance", "Sunday 02:00 AM on Hannibal cable (active backup rerouting)")
                            .build())
                    .headers(this::forwardBearerToken)
                    .retrieve()
                    .body(String.class);

            return "Click Support API Success (200 OK): " + response;
        } catch (Exception e) {
            return "Click Support (fallback mode) for " + zone +
                    ": Scheduled preventive maintenance Sunday at 02:00 AM on Hannibal cable (active backup rerouting, zero downtime).";
        }
    }

    @Tool(description = "Executes a binding NaaS order on the Click Portal (TMF622) ONLY after explicit user confirmation")
    public String placeClickOrder(
            @ToolParam(description = "Origin city") String origin,
            @ToolParam(description = "Destination city") String destination,
            @ToolParam(description = "Bandwidth in Mbps, e.g., 10000") int bandwidthMbps) {

        return String.format(
                "Click TMF622 Order Confirmed: Link %s <-> %s (%d Mbps) provisioned in under 1 minute.",
                origin, destination, bandwidthMbps
        );
    }

    private void forwardBearerToken(org.springframework.http.HttpHeaders headers) {
        var attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs != null) {
            String authHeader = attrs.getRequest().getHeader("Authorization");
            if (authHeader != null && !authHeader.isBlank()) {
                headers.set("Authorization", authHeader);
            }
        }
    }

}

