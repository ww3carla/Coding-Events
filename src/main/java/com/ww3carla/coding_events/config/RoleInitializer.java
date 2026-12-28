package com.ww3carla.coding_events.config;

import com.ww3carla.coding_events.models.Role;
import com.ww3carla.coding_events.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/** Adds the missing roles at startup, so registration also works on an empty database. */
@Component
@RequiredArgsConstructor
public class RoleInitializer implements ApplicationRunner {

    private final RoleRepository roleRepository;

    @Override
    public void run(ApplicationArguments args) {
        for (String name : List.of("USER", "DEVELOPER", "ADMIN")) {
            if (roleRepository.findByRole(name) == null) {
                roleRepository.save(Role.builder().role(name).build());
            }
        }
    }
}
