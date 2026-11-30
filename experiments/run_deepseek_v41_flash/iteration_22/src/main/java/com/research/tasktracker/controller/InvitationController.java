package com.research.tasktracker.controller;

import com.research.tasktracker.dto.InvitationRequest;
import com.research.tasktracker.dto.InvitationResponse;
import com.research.tasktracker.service.InvitationService;
import com.research.tasktracker.service.MembershipService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class InvitationController {

    private final InvitationService invitationService;
    private final MembershipService membershipService;

    public InvitationController(InvitationService invitationService, MembershipService membershipService) {
        this.invitationService = invitationService;
        this.membershipService = membershipService;
    }

    @PostMapping("/api/projects/{projectId}/invitations")
    public ResponseEntity<InvitationResponse> invite(@PathVariable Long projectId,
                                                     @Valid @RequestBody InvitationRequest request) {
        InvitationResponse created = invitationService.invite(projectId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/api/projects/{projectId}/invitations")
    public List<InvitationResponse> listForProject(@PathVariable Long projectId) {
        membershipService.requireAccess(projectId);
        return invitationService.listForProject(projectId);
    }

    @GetMapping("/api/invitations")
    public List<InvitationResponse> listMine() {
        return invitationService.listMine();
    }

    @PostMapping("/api/invitations/{id}/accept")
    public InvitationResponse accept(@PathVariable Long id) {
        return invitationService.accept(id);
    }

    @PostMapping("/api/invitations/{id}/decline")
    public InvitationResponse decline(@PathVariable Long id) {
        return invitationService.decline(id);
    }
}
