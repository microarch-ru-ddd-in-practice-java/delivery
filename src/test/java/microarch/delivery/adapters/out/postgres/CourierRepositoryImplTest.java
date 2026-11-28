package microarch.delivery.adapters.out.postgres;

import microarch.delivery.core.domain.model.Location;
import microarch.delivery.core.domain.model.Volume;
import microarch.delivery.core.domain.model.courier.AssignmentStatus;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.ports.CourierRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CourierRepositoryImplTest extends PostgresIntegrationTestBase {

    @Autowired
    private CourierRepository courierRepository;

    private static Location location(int x, int y) {
        return Location.create(x, y).getValueOrThrow();
    }

    private static Volume volume(int value) {
        return Volume.create(value).getValueOrThrow();
    }

    private static Courier courier(String name, Location location) {
        return Courier.create(name, location).getValueOrThrow();
    }

    @Test
    void shouldAddCourier() {
        // Arrange
        var courier = courier("Ivan", location(4, 6));

        // Act
        courierRepository.save(courier);

        // Assert
        assertThat(courierRepository.findById(courier.getId())).isPresent();
    }

    @Test
    void shouldUpdateCourier() {
        // Arrange
        var orderId = UUID.randomUUID();
        var courier = courier("Anna", location(3, 3));
        courier.take(orderId, volume(2), location(3, 4)).getOrElseThrow();
        courierRepository.save(courier);
        var loaded = courierRepository.findById(courier.getId()).orElseThrow();
        loaded.move(location(3, 4)).getOrElseThrow();
        loaded.complete(orderId).getOrElseThrow();
        loaded.take(UUID.randomUUID(), volume(5), location(9, 9)).getOrElseThrow();

        // Act
        courierRepository.save(loaded);
        var restored = courierRepository.findById(courier.getId()).orElseThrow();

        // Assert
        assertThat(restored.getLocation()).isEqualTo(location(3, 4));
        assertThat(restored.getAssignments()).hasSize(2);
        var completed = restored.getAssignments().stream().filter(a -> a.getOrderId().equals(orderId)).findFirst()
                .orElseThrow();
        assertThat(completed.getStatus()).isEqualTo(AssignmentStatus.COMPLETED);
    }

    @Test
    void shouldFindCourierById() {
        // Arrange
        var target = courier("Ivan", location(4, 6));
        target.take(UUID.randomUUID(), volume(3), location(2, 2)).getOrElseThrow();
        courierRepository.save(target);
        courierRepository.save(courier("Other", location(1, 1)));

        // Act
        var found = courierRepository.findById(target.getId());

        // Assert
        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(target.getId());
        assertThat(found.get().getName()).isEqualTo("Ivan");
        assertThat(found.get().getLocation()).isEqualTo(location(4, 6));
        assertThat(found.get().getAssignments()).hasSize(1);
    }

    @Test
    void shouldReturnEmptyWhenCourierNotFound() {
        // Act
        var restored = courierRepository.findById(UUID.randomUUID());

        // Assert
        assertThat(restored).isEmpty();
    }

    @Test
    void shouldFindAllCouriers() {
        // Arrange
        var first = courier("First", location(1, 1));
        var second = courier("Second", location(10, 10));
        courierRepository.save(first);
        courierRepository.save(second);

        // Act
        var all = courierRepository.findAll();

        // Assert
        assertThat(all).extracting(Courier::getId).containsExactlyInAnyOrder(first.getId(), second.getId());
    }
}
