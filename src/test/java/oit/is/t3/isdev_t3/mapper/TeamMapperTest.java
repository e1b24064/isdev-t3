package oit.is.t3.isdev_t3.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class TeamMapperTest {

  @Autowired
  private TeamMapper teamMapper;

  @Test
  void 同じ表示名でも内部IDが異なれば別々のチームメンバーとして保存できる() {
    long roomId = 9001L;

    teamMapper.insertTeam(roomId, 1);
    teamMapper.insertMember(roomId, 1, "session-A", "たろう");
    teamMapper.insertMember(roomId, 1, "session-B", "たろう");

    List<TeamMapper.TeamMemberRow> members = teamMapper.selectMembersByRoom(roomId);

    assertThat(members).hasSize(2);
    assertThat(members).extracting(TeamMapper.TeamMemberRow::participantId)
        .containsExactlyInAnyOrder("session-A", "session-B");
    assertThat(members).allSatisfy(member -> {
      assertThat(member.teamNumber()).isEqualTo(1);
      assertThat(member.username()).isEqualTo("たろう");
    });

    teamMapper.deleteMembersByRoom(roomId);
    teamMapper.deleteTeamsByRoom(roomId);
  }

  @Test
  void 同じ表示名でも内部IDが異なれば別々の希望として保存できる() {
    long roomId = 9002L;

    teamMapper.insertPreference(roomId, "session-A", "たろう", "session-C");
    teamMapper.insertPreference(roomId, "session-B", "たろう", "session-D");

    List<TeamMapper.PreferenceRow> preferences = teamMapper.selectPreferencesByRoom(roomId);

    assertThat(preferences).hasSize(2);
    assertThat(preferences).extracting(TeamMapper.PreferenceRow::participantId)
        .containsExactlyInAnyOrder("session-A", "session-B");
    assertThat(preferences).allSatisfy(preference ->
        assertThat(preference.username()).isEqualTo("たろう"));

    TeamMapper.PreferenceRow fromA = preferences.stream()
        .filter(p -> p.participantId().equals("session-A"))
        .findFirst()
        .orElseThrow();
    assertThat(fromA.preferredParticipantId()).isEqualTo("session-C");

    TeamMapper.PreferenceRow fromB = preferences.stream()
        .filter(p -> p.participantId().equals("session-B"))
        .findFirst()
        .orElseThrow();
    assertThat(fromB.preferredParticipantId()).isEqualTo("session-D");

    teamMapper.deletePreference(roomId, "session-A");
    teamMapper.deletePreference(roomId, "session-B");
  }
}
