package com.hermes.board.auth.repository;

import com.hermes.board.auth.domain.AuthSession;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthSessionRepository extends JpaRepository<AuthSession, Long> {

  Optional<AuthSession> findByRefreshTokenHash(String refreshTokenHash);
}
