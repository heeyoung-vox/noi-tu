package vn.io.vohuydang.noi_tu_backend.player;

import org.springframework.data.jpa.repository.JpaRepository;

interface PlayerLoginRepository extends JpaRepository<PlayerLogin, PlayerLogin.Key> {
}
