package {{basePackage}}.event;

import lombok.Getter;

import java.util.Objects;

@Getter
public final class {{resourceName}}ChangedEvent {
    private final Long {{resourceVariable}}Id;
    private final Action action;

    private {{resourceName}}ChangedEvent(Long {{resourceVariable}}Id, Action action) {
        this.{{resourceVariable}}Id = Objects.requireNonNull({{resourceVariable}}Id, "{{resourceVariable}}Id");
        this.action = Objects.requireNonNull(action, "action");
    }

    public static {{resourceName}}ChangedEvent created(Long {{resourceVariable}}Id) {
        return new {{resourceName}}ChangedEvent({{resourceVariable}}Id, Action.CREATED);
    }

    public static {{resourceName}}ChangedEvent updated(Long {{resourceVariable}}Id) {
        return new {{resourceName}}ChangedEvent({{resourceVariable}}Id, Action.UPDATED);
    }

    public static {{resourceName}}ChangedEvent removed(Long {{resourceVariable}}Id) {
        return new {{resourceName}}ChangedEvent({{resourceVariable}}Id, Action.REMOVED);
    }

    public enum Action {
        CREATED,
        UPDATED,
        REMOVED
    }
}
