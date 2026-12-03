package vn.io.vohuydang.noi_tu_backend.player;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface PlayerTokenRepository extends JpaRepository<PlayerToken, String> {

    /** The token and its player in one query, so the player can be used after the transaction ends. */
    @Query("select t from PlayerToken t join fetch t.player where t.tokenHash = :tokenHash")
    Optional<PlayerToken> findWithPlayer(String tokenHash);
}
