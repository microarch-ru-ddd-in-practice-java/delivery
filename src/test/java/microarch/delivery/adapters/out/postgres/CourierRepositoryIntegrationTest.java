package microarch.delivery.adapters.out.postgres;

import microarch.delivery.core.domain.model.Courier.Courier;
import microarch.delivery.core.domain.model.Location;
import microarch.delivery.core.domain.model.Status;
import microarch.delivery.core.domain.model.Volume;
import microarch.delivery.core.ports.CourierRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.annotation.DirtiesContext;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CourierRepositoryIntegrationTest extends PostgresIntegrationTestBase {

    @Autowired
    CourierRepository repository;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @BeforeEach
    void clearCouriers() {
        // assignment.courier_id references couriers, so truncate both tables together.
        jdbcTemplate.execute("TRUNCATE TABLE assignment, couriers");
    }

    @Test
    void CanAddCourier() {
        // Arrange
        var location = Location.mustCreate(2, 3);
        var courier = Courier.mustCreate("North courier", location);
        var orderId = UUID.randomUUID();
        var assignmentLocation = Location.mustCreate(2, 4);
        var volume = Volume.mustCreate(7);
        assertThat(courier.assign(orderId, volume, assignmentLocation).isSuccess()).isTrue();
        var assignmentId = courier.getAssignments().getFirst().getId();

        // Act
        repository.save(courier);
        // No test transaction: save commits before findById opens a new persistence context.
        var loaded = repository.findById(courier.getId());

        // Assert
        assertThat(loaded).hasValueSatisfying(saved -> {
            assertThat(saved).isNotSameAs(courier);
            assertThat(saved.getId()).isEqualTo(courier.getId());
            assertThat(saved.getName()).isEqualTo("North courier");
            assertThat(saved.getLocation()).isEqualTo(location);
            assertThat(saved.getTotalVolume()).isEqualTo(volume);
            assertThat(saved.getAssignments()).singleElement().satisfies(assignment -> {
                assertThat(assignment.getId()).isEqualTo(assignmentId);
                assertThat(assignment.getOrderId()).isEqualTo(orderId);
                assertThat(assignment.getVolume()).isEqualTo(volume);
                assertThat(assignment.getAssignmentLocation()).isEqualTo(assignmentLocation);
                assertThat(assignment.getStatus()).isEqualTo(Status.ASSIGNED);
            });
        });
    }

    @Test
    void CanSaveAndCompleteAssignment() {
        // Arrange
        var location = Location.mustCreate(2, 3);
        var courier = Courier.mustCreate("North courier", location);
        var orderId = UUID.randomUUID();
        var assignmentLocation = Location.mustCreate(2, 4);
        var volume = Volume.mustCreate(7);
        assertThat(courier.assign(orderId, volume, assignmentLocation).isSuccess()).isTrue();

        // Act
        repository.save(courier);
        var assigned = repository.findById(courier.getId()).orElseThrow();

        // Assert
        assertThat(assigned.getTotalVolume()).isEqualTo(volume);
        assertThat(assigned.getFreeVolume()).isEqualTo(Volume.mustCreate(13));
        assertThat(assigned.getAssignments()).singleElement().satisfies(assignment -> {
            assertThat(assignment.getOrderId()).isEqualTo(orderId);
            assertThat(assignment.getVolume()).isEqualTo(volume);
            assertThat(assignment.getAssignmentLocation()).isEqualTo(assignmentLocation);
            assertThat(assignment.getStatus()).isEqualTo(Status.ASSIGNED);
        });

        assertThat(assigned.completeAssignment(orderId).isSuccess()).isTrue();
        repository.save(assigned);
        var completed = repository.findById(courier.getId()).orElseThrow();

        assertThat(completed.getTotalVolume()).isEqualTo(Volume.mustCreate(0));
        assertThat(completed.getFreeVolume()).isEqualTo(Volume.mustCreate(20));
        assertThat(completed.getAssignments()).singleElement().satisfies(assignment -> {
            assertThat(assignment.getOrderId()).isEqualTo(orderId);
            assertThat(assignment.getStatus()).isEqualTo(Status.COMPLETED);
        });
    }

    @Test
    void RejectsStaleCourierAssignment() {
        // Arrange
        var location = Location.mustCreate(2, 3);
        var courier = Courier.mustCreate("North courier", location);
        repository.save(courier);
        var current = repository.findById(courier.getId()).orElseThrow();
        var stale = repository.findById(courier.getId()).orElseThrow();
        var acceptedOrderId = UUID.randomUUID();
        var volume = Volume.mustCreate(15);
        assertThat(current.assign(acceptedOrderId, volume, location).isSuccess()).isTrue();
        assertThat(stale.assign(UUID.randomUUID(), volume, location).isSuccess()).isTrue();

        // Act
        repository.save(current);

        // Assert
        assertThatThrownBy(() -> repository.save(stale)).isInstanceOf(OptimisticLockingFailureException.class);
        var saved = repository.findById(courier.getId()).orElseThrow();
        assertThat(saved.getTotalVolume()).isEqualTo(volume);
        assertThat(saved.getAssignments()).singleElement()
                .satisfies(assignment -> assertThat(assignment.getOrderId()).isEqualTo(acceptedOrderId));
    }

    @Test
    void FindByIdReturnsEmptyForUnknownCourier() {
        // Act
        var loaded = repository.findById(UUID.randomUUID());

        // Assert
        assertThat(loaded).isEmpty();
    }

    @Test
    void FindAllReturnsAllCouriers() {
        // Arrange
        var first = Courier.mustCreate("North courier", Location.mustCreate(2, 3));
        var second = Courier.mustCreate("South courier", Location.mustCreate(7, 8));
        repository.save(first);
        repository.save(second);

        // Act
        var loaded = repository.findAll();

        // Assert
        assertThat(loaded).extracting(Courier::getId).containsExactlyInAnyOrder(first.getId(), second.getId());
    }

    @Test
    void FindAllReturnsEmptyWhenNoCouriersExist() {
        // Act
        var loaded = repository.findAll();

        // Assert
        assertThat(loaded).isEmpty();
    }

    @Test
    void CanUpdateCourierLocation() {
        // Arrange
        var courier = Courier.mustCreate("North courier", Location.mustCreate(2, 3));
        repository.save(courier);
        var newLocation = Location.mustCreate(2, 4);
        assertThat(courier.changeLocation(newLocation).isFailure()).isFalse();

        // Act
        repository.save(courier);
        var loaded = repository.findById(courier.getId());

        // Assert
        assertThat(loaded).hasValueSatisfying(saved -> assertThat(saved.getLocation()).isEqualTo(newLocation));
        assertThat(repository.findAll()).extracting(Courier::getId).containsExactly(courier.getId());
    }
}
