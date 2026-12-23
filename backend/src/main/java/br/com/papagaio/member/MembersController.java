package br.com.papagaio.member;

import br.com.papagaio.member.MemberRepository.Person;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class MembersController {
    private final MemberRepository members;

    MembersController(MemberRepository members) {
        this.members = members;
    }

    @GetMapping("/api/members")
    List<Person> people() {
        return members.findPeople();
    }
}
