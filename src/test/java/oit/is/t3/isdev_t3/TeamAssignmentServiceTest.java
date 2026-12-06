package oit.is.t3.isdev_t3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import oit.is.t3.isdev_t3.service.TeamAssignmentService;

class TeamAssignmentServiceTest {

  @Test
  void fourParticipantsFormTwoTeamsWithTwoMembersEach() {
    var service = new TeamAssignmentService();
    var result = service.assign(List.of("a", "b", "c", "d"), Map.of());
    assertEquals(2, result.size());
    assertTrue(result.values().stream().allMatch(team -> team.size() == 2));
  }

  @Test
  void oddParticipantsAreDistributedAcrossTeams() {
    var service = new TeamAssignmentService();
    var result = service.assign(List.of("a", "b", "c", "d", "e"), Map.of());
    assertEquals(2, result.size());
    assertEquals(3, result.get(1).size() + result.get(2).size() > 4
        ? Math.max(result.get(1).size(), result.get(2).size())
        : 0);
    assertTrue(Math.abs(result.get(1).size() - result.get(2).size()) <= 1);
  }

  @Test
  void eachTeamHasAtMostFourMembers() {
    var service = new TeamAssignmentService();
    var result = service.assign(List.of("a", "b", "c", "d", "e", "f", "g", "h", "i"), Map.of());
    assertTrue(result.values().stream().allMatch(team -> team.size() <= 4));
  }

  @Test
  void mutuallyPreferredPairJoinsSameTeam() {
    var service = new TeamAssignmentService();
    var prefs = Map.of("a", "b", "b", "a");
    var result = service.assign(List.of("a", "b", "c", "d", "e"), prefs);
    boolean sameTeam = result.values().stream().anyMatch(team -> team.contains("a") && team.contains("b"));
    assertTrue(sameTeam);
  }

  @Test
  void participantsWithSameUsernameRemainSeparateWhenIdentifiedBySessionId() {
    var service = new TeamAssignmentService();
    var result = service.assign(List.of("session-a", "session-b", "session-c"), Map.of());
    List<String> assignedParticipants = result.values().stream().flatMap(List::stream).toList();

    assertEquals(3, assignedParticipants.size());
    assertEquals(1, assignedParticipants.stream().filter("session-a"::equals).count());
    assertEquals(1, assignedParticipants.stream().filter("session-b"::equals).count());
  }

  @Test
  void throwsWhenMoreThanFortyParticipants() {
    var service = new TeamAssignmentService();
    List<String> many = new ArrayList<>();
    for (int i = 0; i < 41; i++) {
      many.add("u" + i);
    }
    assertThrows(IllegalArgumentException.class, () -> service.assign(many, Map.of()));
  }
}
