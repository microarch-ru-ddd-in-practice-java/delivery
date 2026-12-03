package microarch.delivery.core.domain.model.Courier;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import libs.ddd.BaseEntity;
import libs.errs.Error;
import libs.errs.Result;
import libs.errs.UnitResult;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import microarch.delivery.core.domain.model.Location;
import microarch.delivery.core.domain.model.Status;
import microarch.delivery.core.domain.model.Volume;

import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "assignment")
@NoArgsConstructor(force = true, access = AccessLevel.PROTECTED)

public final class Assignment extends BaseEntity<UUID> {

    @Column(name = "orderId")
    @Getter
    private final UUID orderId;

    @Embedded
    @Getter
    private final Volume volume;

    @Embedded
    @Getter
    private final Location assignmentLocation;

    @Embedded
    @Getter
    private final Location courierLocation;

    @Column(name = "status")
    @Getter
    private Status status;

    private Assignment(UUID orderId, Volume volume, Status status, Location assignmentLocation, Location courierLocation) {
        super(UUID.randomUUID());
        this.orderId = orderId;
        this.volume = volume;
        this.status = status;
        this.assignmentLocation = assignmentLocation;
        this.courierLocation = courierLocation;
    }

    public static Result<Assignment, Error> create(UUID orderId, Volume volume, Status status,
                                                   Location assignmentLocation, Location courierLocation) {
        Objects.requireNonNull(orderId, "orderId");
        Objects.requireNonNull(volume, "volume");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(assignmentLocation, "assignmentLocation");
        Objects.requireNonNull(courierLocation, "courierLocation");

        if (status.equals(Status.COMPLETED)) {
            return Result.failure(Errors.assignmentMustBeAssigned());
        }
        var assignment = new Assignment(orderId, volume, status, assignmentLocation, courierLocation);
        return Result.success(assignment);
    }

    public static Assignment mustCreate(UUID orderId, Volume volume, Status status,
                                        Location assignmentLocation, Location courierLocation) {
        return create(orderId, volume, status, assignmentLocation, courierLocation).getValueOrThrow();
    }

    public UnitResult<Error> setCompleted() {
        int distance = assignmentLocation.distance(courierLocation);
        if (distance > 1) {
            return UnitResult.failure(Errors.assignmentMustBeAssigned());
        }
        status = Status.COMPLETED;
        return UnitResult.success();
    }

    public static class Errors {
        public static Error assignmentMustBeAssigned() {
            return Error.of("assignment.must.have.assigned.state",
                    "Assignment must have assigned state");
        }

        public static Error courierTooFarFromAssignment() {
            return Error.of("courier.too.far.from.assignment",
                    "Cannot complete assignment. Courier too far.");
        }
    }
}