package dev.ironlog.player;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "player_profile")
public class PlayerProfile {
    @Id @Column(name = "user_id") private UUID userId;
    private String name;
    // Só o motor de XP altera o total: editar o perfil não pode sobrescrevê-lo.
    @Column(name = "total_xp", updatable = false) private long totalXp;
    @Column(name = "joined_at") private Instant joinedAt;

    protected PlayerProfile() {}
    public PlayerProfile(UUID userId, String name) {
        this.userId = userId; this.name = name; this.joinedAt = Instant.now();
    }
    public String getName() { return name; }
    public long getTotalXp() { return totalXp; }
    public Instant getJoinedAt() { return joinedAt; }
    public void rename(String name) { this.name = name; }
}
