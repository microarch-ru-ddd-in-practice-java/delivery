package microarch.delivery.core.domain.services;

import libs.errs.Error;
import libs.errs.Guard;
import libs.errs.Result;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.model.order.OrderStatus;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

@Service
public class OrderDispatcherImpl implements OrderDispatcher {

    @Override
    public Result<Courier, Error> dispatch(Order order, List<Courier> couriers) {
        var err = Guard.combine(Guard.againstNull(order, "order"), Guard.againstNull(couriers, "couriers"));
        if (err != null) {
            return Result.failure(err);
        }

        if (order.getStatus() != OrderStatus.CREATED) {
            return Result.failure(Errors.orderIsNotCreated(order));
        }

        var chosenCourier = couriers.stream().filter(Objects::nonNull)
                .filter(courier -> courier.isCanTake(order.getVolume()).isSuccess())
                .min(Comparator.comparingInt(courier -> courier.getLocation().calculateDistance(order.getLocation())));

        if (chosenCourier.isEmpty()) {
            return Result.failure(Errors.suitableCourierNotFound(order));
        }

        var courier = chosenCourier.get();

        var takeResult = courier.take(order.getId(), order.getVolume(), order.getLocation());
        if (takeResult.isFailure()) {
            return Result.failure(takeResult.getError());
        }

        var assignResult = order.assign();
        if (assignResult.isFailure()) {
            return Result.failure(assignResult.getError());
        }

        return Result.success(courier);
    }

    public static final class Errors {

        public static Error orderIsNotCreated(Order order) {
            return Error.of("order.is.not.created", "Order " + order.getId() + " has status " + order.getStatus()
                    + ", only CREATED can be dispatched.");
        }

        public static Error suitableCourierNotFound(Order order) {
            return Error.of("suitable.courier.not.found", "No available courier can take order " + order.getId() + ".");
        }
    }
}
