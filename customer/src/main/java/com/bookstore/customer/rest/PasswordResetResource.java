package com.bookstore.customer.rest;

import com.bookstore.customer.api.PasswordResetFacade;
import com.bookstore.customer.rest.AccountRequests.PasswordResetRequest;
import com.bookstore.customer.rest.AccountRequests.ResetLinkRequest;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

/**
 * Resetting a forgotten password, open to visitors (ACC-9).
 *
 * <table>
 *   <caption>Endpoints</caption>
 *   <tr><td>{@code POST /api/v1/password-resets}</td><td>ask for a link; always 202, whether or not the
 *       address is registered</td></tr>
 *   <tr><td>{@code PUT /api/v1/password-resets}</td><td>choose a new password with the link's token; 204,
 *       or 422 if the link is unknown, expired or used</td></tr>
 * </table>
 */
@Path("password-resets")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@ApplicationScoped
public class PasswordResetResource {

    private final PasswordResetFacade resets;

    /**
     * Creates the resource.
     *
     * @param resets the password reset use cases
     */
    @Inject
    public PasswordResetResource(PasswordResetFacade resets) {
        this.resets = resets;
    }

    /** For the CDI container's client proxy only; never called by the application. */
    protected PasswordResetResource() {
        this(null);
    }

    /** @param request the e-mail address @return 202, whatever the address */
    @POST
    public Response requestReset(@Valid @NotNull ResetLinkRequest request) {
        resets.requestReset(request.email());
        return Response.accepted().build();
    }

    /** @param reset the token and the new password */
    @PUT
    public void resetPassword(@Valid @NotNull PasswordResetRequest reset) {
        resets.resetPassword(reset.token(), reset.newPassword());
    }
}
