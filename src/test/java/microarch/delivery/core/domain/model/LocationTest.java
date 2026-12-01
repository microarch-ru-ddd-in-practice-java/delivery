package microarch.delivery.core.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.ValueSources;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

public class LocationTest {

    @Test
    void derivedAggregate() {
        assertThat(Location.class.getSuperclass().getSimpleName()).isEqualTo("ValueObject");
    }

    @Test
    void shouldBeCorrectWhenParamsAreCorrectOnCreated() {
        var result = Location.create(1, 2);

        // Assert
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue().getX()).isEqualTo(1);
        assertThat(result.getValue().getY()).isEqualTo(2);
    }

    @Test
    void shouldReturnErrorWhenParamsAreNotCorrectOnCreated() {
        // Assert

        // Act
        var result1 = Location.create(0, 0);
        var result2 = Location.create(0, 1);
        var result3 = Location.create(1, 0);
        var result4 = Location.create(11, 1);
        var result5 = Location.create(1, 11);

        // Assert
        assertThat(result1.isSuccess()).isFalse();
        assertThat(result1.getError()).isNotNull();

        assertThat(result2.isSuccess()).isFalse();
        assertThat(result2.getError()).isNotNull();

        assertThat(result3.isSuccess()).isFalse();
        assertThat(result3.getError()).isNotNull();

        assertThat(result4.isSuccess()).isFalse();
        assertThat(result4.getError()).isNotNull();

        assertThat(result5.isSuccess()).isFalse();
        assertThat(result5.getError()).isNotNull();
    }

    @Test
    public void shouldBeEqualWhenAllPropertiesIsEqual() {
        // Arrange
        var first = Location.mustCreate(1, 1);
        var second = Location.mustCreate(1, 1);

        // Act
        var result = first.equals(second);

        // Assert
        assertThat(result).isTrue();
    }

    @Test
    public void shouldBeNotEqualWhenOneOfPropertiesIsNotEqual() {
        // Arrange
        var first = Location.mustCreate(1, 2);
        var second = Location.mustCreate(2, 1);

        // Act
        var result = first.equals(second);

        // Assert
        assertThat(result).isFalse();
    }

    @Test
    void shouldReturnCorrectDistance() {
        var location1 = Location.mustCreate(2, 6);
        var location2 = Location.mustCreate(4, 9);

        assertThat(location1.distance(location2)).isEqualTo(5);
        assertThat(location2.distance(location1)).isEqualTo(5);
        assertThat(location1.distance(location1)).isEqualTo(0);
    }
}
