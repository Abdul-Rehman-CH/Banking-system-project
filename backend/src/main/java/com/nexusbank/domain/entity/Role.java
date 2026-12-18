package com.nexusbank.domain.entity;

import com.nexusbank.domain.enums.RoleName;
import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "roles")
public class Role {
    @Id
    @Column(name = "role_id", nullable = false, updatable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "name", nullable = false, unique = true, length = 32)
    private RoleName name;

    @Column(name = "description", nullable = false, length = 255)
    private String description;

    protected Role() {}

    public Role(UUID id, RoleName name, String description) {
        this.id = id;
        this.name = name;
        this.description = description;
    }

    public UUID getId() { return id; }
    public RoleName getName() { return name; }
    public String getDescription() { return description; }
}