package oit.is.t3.isdev_t3.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface TeamMapper {

  @Delete("DELETE FROM team_preferences WHERE room_id = #{roomId} AND participant_id = #{participantId}")
  void deletePreference(@Param("roomId") long roomId, @Param("participantId") String participantId);

  @Insert("INSERT INTO team_preferences (room_id, participant_id, username, preferred_participant_id) "
      + "VALUES (#{roomId}, #{participantId}, #{username}, #{preferredParticipantId})")
  void insertPreference(@Param("roomId") long roomId, @Param("participantId") String participantId,
      @Param("username") String username,
      @Param("preferredParticipantId") String preferredParticipantId);

  @Select("SELECT participant_id AS participantId, username, "
      + "preferred_participant_id AS preferredParticipantId "
      + "FROM team_preferences WHERE room_id = #{roomId}")
  List<PreferenceRow> selectPreferencesByRoom(long roomId);

  @Delete("DELETE FROM team_members WHERE room_id = #{roomId}")
  void deleteMembersByRoom(long roomId);

  @Delete("DELETE FROM teams WHERE room_id = #{roomId}")
  void deleteTeamsByRoom(long roomId);

  @Insert("INSERT INTO teams (room_id, team_number) VALUES (#{roomId}, #{teamNumber})")
  void insertTeam(@Param("roomId") long roomId, @Param("teamNumber") int teamNumber);

  @Insert("INSERT INTO team_members (room_id, team_number, participant_id, username) "
      + "VALUES (#{roomId}, #{teamNumber}, #{participantId}, #{username})")
  void insertMember(@Param("roomId") long roomId, @Param("teamNumber") int teamNumber,
      @Param("participantId") String participantId, @Param("username") String username);

  @Select("SELECT team_number AS teamNumber, participant_id AS participantId, username "
      + "FROM team_members WHERE room_id = #{roomId} ORDER BY team_number")
  List<TeamMemberRow> selectMembersByRoom(long roomId);

  record PreferenceRow(String participantId, String username, String preferredParticipantId) {
  }

  record TeamMemberRow(int teamNumber, String participantId, String username) {
  }
}
