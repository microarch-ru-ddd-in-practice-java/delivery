package microarch.delivery.core.domain.services;

import microarch.delivery.core.domain.model.Location;
import microarch.delivery.core.domain.model.Volume;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.model.order.OrderStatus;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OrderDispatcherImplTest {

    private final OrderDispatcher dispatcher = new OrderDispatcherImpl();

    private static Location location(int x, int y) {
        return Location.create(x, y).getValueOrThrow();
    }

    private static Order order(int volume, Location location) {
        return Order.create(UUID.randomUUID(), location, Volume.create(volume).getValueOrThrow()).getValueOrThrow();
    }

    private static Courier courier(String name, Location location) {
        return Courier.create(name, location).getValueOrThrow();
    }

    private static void fill(Courier courier, int volume) {
        courier.take(UUID.randomUUID(), Volume.create(volume).getValueOrThrow(), courier.getLocation())
                .getOrElseThrow();
    }

    @Test
    void shouldAssignOrderToNearestCourier() {
        // Arrange
        var order = order(5, location(5, 5));
        var far = courier("far", location(1, 1));
        var near = courier("near", location(5, 6));
        var middle = courier("middle", location(3, 3));

        // Act
        var result = dispatcher.dispatch(order, List.of(far, near, middle));

        // Assert
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isSameAs(near);
    }

    @Test
    void shouldBringCourierAndOrderToConsistentState() {
        // Arrange
        var order = order(5, location(5, 5));
        var courier = courier("courier", location(1, 1));

        // Act
        var result = dispatcher.dispatch(order, List.of(courier));

        // Assert
        assertThat(result.isSuccess()).isTrue();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.ASSIGNED);
        assertThat(courier.getAssignments()).hasSize(1);
        var assignment = courier.getAssignments().getFirst();
        assertThat(assignment.getOrderId()).isEqualTo(order.getId());
        assertThat(assignment.getVolume()).isEqualTo(order.getVolume());
    }

    @Test
    void shouldSkipFullCourierEvenIfItIsNearest() {
        // Arrange
        var order = order(5, location(5, 5));
        var nearButFull = courier("near", location(5, 5));
        fill(nearButFull, 18);
        var far = courier("far", location(10, 10));

        // Act
        var result = dispatcher.dispatch(order, List.of(nearButFull, far));

        // Assert
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isSameAs(far);
        assertThat(nearButFull.getAssignments()).hasSize(1);
    }

    @Test
    void shouldTryCouriersByDistanceUntilOneCanTake() {
        // Arrange
        var order = order(5, location(5, 5));
        var farthest = courier("farthest", location(10, 10));
        var nearestFull = courier("nearestFull", location(5, 5));
        fill(nearestFull, 20);
        var thirdFree = courier("thirdFree", location(3, 3));
        var secondFull = courier("secondFull", location(5, 6));
        fill(secondFull, 16);

        // Act
        var result = dispatcher.dispatch(order, List.of(farthest, nearestFull, thirdFree, secondFull));

        // Assert
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isSameAs(thirdFree);
        assertThat(farthest.getAssignments()).isEmpty();
    }

    @Test
    void shouldAssignToCourierWhenOrderFillsItExactly() {
        // Arrange
        var order = order(5, location(5, 5));
        var courier = courier("courier", location(5, 5));
        fill(courier, 15);

        // Act
        var result = dispatcher.dispatch(order, List.of(courier));

        // Assert
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isSameAs(courier);
    }

    @Test
    void shouldFailWhenAllCouriersAreFull() {
        // Arrange
        var order = order(5, location(5, 5));
        var first = courier("first", location(1, 1));
        fill(first, 20);
        var second = courier("second", location(2, 2));
        fill(second, 16);

        // Act
        var result = dispatcher.dispatch(order, List.of(first, second));

        // Assert
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError().getCode()).isEqualTo("suitable.courier.not.found");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CREATED);
        assertThat(first.getAssignments()).hasSize(1);
        assertThat(second.getAssignments()).hasSize(1);
    }

    @Test
    void shouldFailWhenNoCouriers() {
        // Arrange
        var order = order(5, location(5, 5));

        // Act
        var result = dispatcher.dispatch(order, List.of());

        // Assert
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError().getCode()).isEqualTo("suitable.courier.not.found");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CREATED);
    }

    @Test
    void shouldIgnoreNullCouriersInList() {
        // Arrange
        var order = order(5, location(5, 5));
        var courier = courier("courier", location(1, 1));
        var couriers = new ArrayList<Courier>();
        couriers.add(null);
        couriers.add(courier);

        // Act
        var result = dispatcher.dispatch(order, couriers);

        // Assert
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isSameAs(courier);
    }

    @Test
    void shouldFailWhenOrderIsNotCreated() {
        // Arrange
        var order = order(5, location(5, 5));
        order.assign().getOrElseThrow();
        var courier = courier("courier", location(1, 1));

        // Act
        var result = dispatcher.dispatch(order, List.of(courier));

        // Assert
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError().getCode()).isEqualTo("order.is.not.created");
        assertThat(courier.getAssignments()).isEmpty();
    }

    @Test
    void shouldFailWhenOrderIsNull() {
        // Act
        var result = dispatcher.dispatch(null, List.of(courier("courier", location(1, 1))));

        // Assert
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError().getMessage()).contains("order");
    }

    @Test
    void shouldFailWhenCouriersIsNull() {
        // Act
        var result = dispatcher.dispatch(order(5, location(5, 5)), null);

        // Assert
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError().getMessage()).contains("couriers");
    }

    @Test
    void shouldNotAssignSameOrderTwice() {
        // Arrange
        var order = order(5, location(5, 5));
        var first = courier("first", location(5, 5));
        var second = courier("second", location(6, 6));
        dispatcher.dispatch(order, List.of(first, second)).getValueOrThrow();

        // Act
        var result = dispatcher.dispatch(order, List.of(first, second));

        // Assert
        assertThat(result.isFailure()).isTrue();
        assertThat(first.getAssignments()).hasSize(1);
        assertThat(second.getAssignments()).isEmpty();
    }
}
