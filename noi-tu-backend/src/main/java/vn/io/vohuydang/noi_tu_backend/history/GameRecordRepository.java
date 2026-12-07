package vn.io.vohuydang.noi_tu_backend.history;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface GameRecordRepository extends JpaRepository<GameRecord, UUID> {
}
