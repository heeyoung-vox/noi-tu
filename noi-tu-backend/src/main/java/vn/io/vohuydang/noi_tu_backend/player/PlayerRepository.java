package vn.io.vohuydang.noi_tu_backend.player;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface PlayerRepository extends JpaRepository<Player, UUID> {
}
