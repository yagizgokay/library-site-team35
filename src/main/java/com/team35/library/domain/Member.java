package com.team35.library.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A registered library user: a member who borrows, or a librarian who runs the desk. */
@Entity
@Table(name = "members")
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String username;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private MemberCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Role role;

    @Column(nullable = false)
    private boolean active;

    /** BCrypt hash of the password; null means the account cannot sign in (LIB-38). */
    @Column(name = "password_hash", length = 100)
    private String passwordHash;

    protected Member() {
        // for JPA
    }

    public Member(String username, String fullName, MemberCategory category, Role role) {
        this.username = username;
        this.fullName = fullName;
        this.category = category;
        this.role = role;
        this.active = true;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getFullName() {
        return fullName;
    }

    public MemberCategory getCategory() {
        return category;
    }

    public Role getRole() {
        return role;
    }

    public boolean isActive() {
        return active;
    }

    /** Marks the account inactive, for example after the member left or graduated (S1-Q12). */
    public void deactivate() {
        this.active = false;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    /** Stores an already hashed password; the plain password is never stored. */
    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }
}
