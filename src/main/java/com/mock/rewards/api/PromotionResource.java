package com.mock.rewards.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.mock.rewards.model.Promotion;
import com.mock.rewards.service.PromotionService;
import com.mock.rewards.service.PromotionService.Change;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Path("/rewards/promotions")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed({"rewards-reader", "rewards-admin"})
public class PromotionResource {
    private static final Set<String> FIELDS = Set.of("category", "multiplier", "startsAt", "endsAt", "endNow");

    @Inject PromotionService service;

    @GET
    public List<Promotion> list(@QueryParam("category") String category) throws SQLException {
        return service.list(category == null ? null : normalizeCategory(category));
    }

    @GET
    @Path("/{id}")
    public Promotion get(@PathParam("id") long id) throws SQLException {
        return service.get(id);
    }

    @POST
    @RolesAllowed("rewards-admin")
    public Response create(JsonNode body, @Context UriInfo uri) throws SQLException {
        Promotion promotion = service.create(parse(body));
        return Response.created(uri.getAbsolutePathBuilder().path(Long.toString(promotion.id())).build())
                .entity(promotion).build();
    }

    @PATCH
    @Path("/{id}")
    @RolesAllowed("rewards-admin")
    public Promotion update(@PathParam("id") long id, JsonNode body) throws SQLException {
        return service.update(id, parse(body));
    }

    @DELETE
    @Path("/{id}")
    @RolesAllowed("rewards-admin")
    public Response delete(@PathParam("id") long id) throws SQLException {
        service.delete(id);
        return Response.noContent().build();
    }

    private static Change parse(JsonNode body) {
        if (body == null || !body.isObject() || body.isEmpty()) {
            throw badRequest("Provide a JSON object with promotion fields");
        }
        body.fieldNames().forEachRemaining(field -> {
            if (!FIELDS.contains(field)) throw badRequest("Unknown promotion field: " + field);
        });
        JsonNode category = body.get("category");
        if (category != null && !category.isTextual()) throw badRequest("category must be a string");
        JsonNode multiplier = body.get("multiplier");
        if (multiplier != null && (!multiplier.isIntegralNumber() || !multiplier.canConvertToInt()
                || multiplier.intValue() <= 0)) {
            throw badRequest("multiplier must be a positive integer");
        }
        JsonNode endNow = body.get("endNow");
        if (endNow != null && (!endNow.isBoolean() || !endNow.booleanValue() || body.size() != 1)) {
            throw badRequest("Use endNow: true by itself");
        }
        return new Change(category == null ? null : normalizeCategory(category.textValue()),
                multiplier == null ? null : multiplier.intValue(),
                parseTimestamp(body.get("startsAt"), "startsAt"),
                body.has("endsAt"), parseTimestamp(body.get("endsAt"), "endsAt"), endNow != null);
    }

    private static String normalizeCategory(String category) {
        String normalized = category.strip().toUpperCase(Locale.ROOT);
        if (normalized.isEmpty() || normalized.length() > 40) {
            throw badRequest("category must contain between 1 and 40 characters");
        }
        return normalized;
    }

    private static OffsetDateTime parseTimestamp(JsonNode value, String field) {
        if (value == null || ("endsAt".equals(field) && value.isNull())) return null;
        if (value.isTextual()) {
            try {
                return OffsetDateTime.parse(value.textValue()).withOffsetSameInstant(ZoneOffset.UTC);
            } catch (DateTimeParseException ignored) {
                // Report malformed and missing offsets with the same validation error.
            }
        }
        throw badRequest(field + " must be an ISO-8601 timestamp with an offset");
    }

    private static BadRequestException badRequest(String message) {
        return new BadRequestException(message, Response.status(400).entity(Map.of("error", message))
                .type(MediaType.APPLICATION_JSON).build());
    }
}
