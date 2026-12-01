package com.bookstore.customer.rest;

import com.bookstore.customer.api.FavoriteFacade;
import com.bookstore.shared.kernel.identity.BookId;
import com.bookstore.shared.kernel.identity.CustomerId;
import com.bookstore.shared.web.Callers;
import com.bookstore.shared.web.PageResponse;
import com.bookstore.shared.web.Params;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;

/**
 * The signed-in customer's favorite books (ACC-10). Like the rest of {@code /me}, the customer is
 * never named in the path. {@code PUT} and {@code DELETE} are idempotent: both answer 204 whether
 * or not the book was already there.
 *
 * <table>
 *   <caption>Endpoints</caption>
 *   <tr><td>{@code GET /api/v1/me/favorites?page=&size=}</td><td>the favorite book ids, newest first</td></tr>
 *   <tr><td>{@code PUT /api/v1/me/favorites/{bookId}}</td><td>keep a book (404 if it is not sold,
 *   422 {@code favorite.limit-reached} when the list is full)</td></tr>
 *   <tr><td>{@code DELETE /api/v1/me/favorites/{bookId}}</td><td>take it off</td></tr>
 * </table>
 */
@Path("me/favorites")
@Produces(MediaType.APPLICATION_JSON)
@ApplicationScoped
public class FavoriteResource {

    private final FavoriteFacade favorites;

    /**
     * Creates the resource.
     *
     * @param favorites the favorite use cases
     */
    @Inject
    public FavoriteResource(FavoriteFacade favorites) {
        this.favorites = favorites;
    }

    /** For the CDI container's client proxy only; never called by the application. */
    protected FavoriteResource() {
        this(null);
    }

    /** @param security the request's security @param page the page @param size its size @return the book ids */
    @GET
    public PageResponse<Long> list(@Context SecurityContext security, @QueryParam("page") String page,
                                   @QueryParam("size") String size) {
        return PageResponse.of(favorites.favorites(me(security), PageResponse.pageOf(page, size)).map(BookId::value));
    }

    /** @param security the request's security @param bookId the book to keep */
    @PUT
    @Path("{bookId}")
    public void add(@Context SecurityContext security, @PathParam("bookId") String bookId) {
        favorites.add(me(security), BookId.of(Params.id("bookId", bookId)));
    }

    /** @param security the request's security @param bookId the book to take off */
    @DELETE
    @Path("{bookId}")
    public void remove(@Context SecurityContext security, @PathParam("bookId") String bookId) {
        favorites.remove(me(security), BookId.of(Params.id("bookId", bookId)));
    }

    private static CustomerId me(SecurityContext security) {
        return Callers.customer(security).customerId();
    }
}
