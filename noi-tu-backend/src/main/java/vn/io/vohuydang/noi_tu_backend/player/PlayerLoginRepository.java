package vn.io.vohuydang.noi_tu_backend.player;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface PlayerLoginRepository extends JpaRepository<PlayerLogin, PlayerLogin.Key> {

    @Query("select l.id.provider from PlayerLogin l where l.player.id = :playerId order by l.id.provider")
    List<String> findProviders(UUID playerId);
}
