package com.mock.rewards.api;

import com.mock.rewards.service.TransactionService;
import com.mock.rewards.model.UserRewards;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.sql.SQLException;
import java.util.Map;

@Path("/rewards")
@Produces(MediaType.APPLICATION_JSON)
public class RewardResource {
    @Inject TransactionService service;

    @POST
    @Path("/import")
    @Consumes(MediaType.TEXT_PLAIN)
    public Response importTransactions(String csv) throws SQLException {
        try {
            return Response.ok(service.importCsv(csv)).build();
        } catch (IllegalArgumentException e) {
            return Response.status(400).entity(Map.of("error", e.getMessage())).build();
        }
    }

    @GET
    @Path("/users/{userId}")
    public UserRewards userRewards(@PathParam("userId") String userId) throws SQLException {
        return service.userRewards(userId);
    }
}
