package dev.ironlog.identity;

import jakarta.persistence.*;
import java.util.UUID;

@Entity @Table(name = "app_user")
public class AppUser {
    @Id private UUID id;
    private String email;
    @Column(name = "password_hash") private String passwordHash;
    private String timezone;

    protected AppUser() {}
    AppUser(String email, String passwordHash, String timezone) {
        this.id = UUID.randomUUID();
        this.email = email;
        this.passwordHash = passwordHash;
        this.timezone = timezone;
    }
    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getTimezone() { return timezone; }
    void changeTimezone(String timezone) { this.timezone = timezone; }
    void changePassword(String hash) { this.passwordHash = hash; }
}
