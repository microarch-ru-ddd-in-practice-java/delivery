package microarch.delivery.core.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import libs.ddd.ValueObject;
import libs.errs.Error;
import libs.errs.Guard;
import libs.errs.Result;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

import static java.lang.Math.abs;
import static java.lang.Math.tan;

@Embeddable
@Getter
@NoArgsConstructor(force = true, access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public final class Location extends ValueObject<Location> {
    @Column(name = "x")
    private final int x;

    @Column(name = "y")
    private final int y;

    public static Result<Location, Error> create(int x, int y) {
        var err = Guard.combine(
                Guard.againstOutOfRange(x, 1, 10, "x"),
                Guard.againstOutOfRange(y, 1, 10, "y"));
        if (err != null)
            return Result.failure(err);

        return Result.success(new Location(x, y));
    }

    public int distance(Location other) {
        return abs(this.x - other.x) + abs(this.y - other.y);
    }

    public static Location mustCreate(int x, int y) {
        return create(x, y).getValueOrThrow();
    }

    @Override
    protected Iterable<Object> equalityComponents() {
        return List.of(this.x, this.y);
    }
}