package pe.edu.vallegrande.losqueensagro.service.support;

import reactor.core.publisher.Mono;

import java.util.function.Consumer;
import java.util.function.Function;

public final class LifecycleTransitionSupport {

    private LifecycleTransitionSupport() {
    }

    public static <T> Mono<T> deactivate(
            Mono<T> source,
            Consumer<T> setInactive,
            Consumer<T> setDeletedDate,
            Function<T, Mono<T>> save) {
        return source.flatMap(existing -> {
            setInactive.accept(existing);
            setDeletedDate.accept(existing);
            return save.apply(existing);
        });
    }

    public static <T> Mono<T> restore(
            Mono<T> source,
            Consumer<T> setActive,
            Consumer<T> setRestoredDate,
            Function<T, Mono<T>> save) {
        return source.flatMap(existing -> {
            setActive.accept(existing);
            setRestoredDate.accept(existing);
            return save.apply(existing);
        });
    }

}
