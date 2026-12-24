package br.com.papagaio.poll;

enum PollKind {
    /** Opções livres, e todos veem quem votou em quê. */
    COMMON,
    /** "Quem do grupo?": as opções são os membros, e o voto é secreto. */
    WHO_DESERVES
}
