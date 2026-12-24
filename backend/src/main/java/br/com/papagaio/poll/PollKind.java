package br.com.papagaio.poll;

enum PollKind {
    /** Opções livres, e todos veem quem votou em quê. */
    COMMON,
    /** "Quem do grupo?": as opções são os membros, e o voto é secreto. */
    WHO_DESERVES,
    /** "Quem disse isso?": três membros, um deles certo. A resposta aparece na página da frase, depois de encerrada. */
    WHO_SAID
}
