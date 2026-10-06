package com.gnilc.fission.setting;

import org.springframework.stereotype.Component;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
public class SettingKeyRegistry {
    private final Set<String> logNames;
    public SettingKeyRegistry(List<SettingKey<?>> moduleKeys) {
        Set<String> names = new HashSet<>(SettingKeys.names());
        for (SettingKey<?> key : moduleKeys) names.addAll(key.getLogNames());
        logNames = Set.copyOf(names);
    }
    public boolean supportsLogName(String name) { return logNames.contains(name); }
}
