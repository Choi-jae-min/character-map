package com.example.charactermap.repository;

import com.example.charactermap.common.NotFoundException;
import com.example.charactermap.domain.Invite;
import com.example.charactermap.domain.Invite.Status;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InviteRepository extends JpaRepository<Invite, Long> {
    List<Invite> findByMapIdAndStatusOrderByCreatedAtAsc(Long mapId, Status status);

    List<Invite> findByInviteeIdAndStatusOrderByCreatedAtDesc(Long inviteeId, Status status);

    List<Invite> findByMapIdAndInviteeIdAndStatus(Long mapId, Long inviteeId, Status status);

    default Invite getOrThrow(Long id) {
        return findById(id).orElseThrow(() -> new NotFoundException("초대가 없어요: " + id));
    }
}
