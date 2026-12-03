package com.bookstore.customer.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bookstore.shared.kernel.error.DomainException;
import com.bookstore.shared.kernel.error.RuleViolationException;

import org.junit.jupiter.api.Test;

/** The size limit of a favorite list (ACC-10). */
class FavoritePolicyTest {

    @Test
    void thereIsRoomUntilTheLimit() {
        assertThatCode(() -> FavoritePolicy.checkRoomForOneMore(0)).doesNotThrowAnyException();
        assertThatCode(() -> FavoritePolicy.checkRoomForOneMore(FavoritePolicy.MAX_FAVORITES - 1))
                .doesNotThrowAnyException();
    }

    @Test
    void aFullListTakesNoMore() {
        assertThatThrownBy(() -> FavoritePolicy.checkRoomForOneMore(FavoritePolicy.MAX_FAVORITES))
                .isInstanceOf(RuleViolationException.class)
                .extracting(error -> ((DomainException) error).code())
                .isEqualTo(FavoritePolicy.LIMIT_REACHED);
    }
}
