package com.nexusbank.repository;

import com.nexusbank.domain.entity.Role;
import com.nexusbank.domain.enums.RoleName;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, UUID> {
    Optional<Role> findByName(RoleName name);
}