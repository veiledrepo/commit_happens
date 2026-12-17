package com.dundermufflin.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;

@MappedSuperclass
public abstract class VersionedAuditedEntity extends AuditedEntity {
    // Leave null on transient entities; Hibernate assigns the initial version.
    @Version
    @Column(nullable = false)
    private Long version;

    public Long getVersion() { return version; }
}
