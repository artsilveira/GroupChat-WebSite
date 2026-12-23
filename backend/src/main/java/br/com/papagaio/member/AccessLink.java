package br.com.papagaio.member;

import java.util.UUID;

/** Um convite tem {@code invitedName}. Um link de nova senha tem {@code memberId}. */
record AccessLink(UUID groupId, UUID memberId, String invitedName) {}
