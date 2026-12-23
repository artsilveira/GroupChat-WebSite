package br.com.papagaio.member;

import java.util.UUID;

public record Member(
        UUID id,
        UUID groupId,
        String username,
        String displayName,
        String passwordHash,
        int passwordVersion,
        boolean admin) {}
