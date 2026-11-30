package com.research.tasktracker.controller;

import com.research.tasktracker.dto.InvitationRequest;
import com.research.tasktracker.dto.InvitationResponse;
import com.research.tasktracker.dto.MemberResponse;
import com.research.tasktracker.dto.MemberRoleRequest;
import com.research.tasktracker.model.InvitationStatus;
import com.research.tasktracker.service.MembershipService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class MembershipController {

    private final MembershipService membershipService;

    public MembershipController(MembershipService membershipService) {
        this.membershipService = membershipService;
    }

    @PostMapping("/projects/{projectId}/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    public InvitationResponse invite(@PathVariable Long projectId,
                                     @Valid @RequestBody InvitationRequest request) {
        return membershipService.invite(projectId, request);
    }

    @GetMapping("/projects/{projectId}/invitations")
    public List<InvitationResponse> projectInvitations(@PathVariable Long projectId) {
        return membershipService.listProjectInvitations(projectId);
    }

    @GetMapping("/projects/{projectId}/members")
    public List<MemberResponse> members(@PathVariable Long projectId) {
        return membershipService.listMembers(projectId);
    }

    @PutMapping("/projects/{projectId}/members/{username}/role")
    public MemberResponse changeRole(@PathVariable Long projectId, @PathVariable String username,
                                     @Valid @RequestBody MemberRoleRequest request) {
        return membershipService.changeRole(projectId, username, request.getRole());
    }

    @DeleteMapping("/projects/{projectId}/members/{username}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@PathVariable Long projectId, @PathVariable String username) {
        membershipService.removeMember(projectId, username);
    }

    @GetMapping("/invitations")
    public List<InvitationResponse> myInvitations(@RequestParam(required = false) InvitationStatus status) {
        return membershipService.myInvitations(status);
    }

    @PostMapping("/invitations/{id}/accept")
    public InvitationResponse accept(@PathVariable Long id) {
        return membershipService.accept(id);
    }

    @PostMapping("/invitations/{id}/decline")
    public InvitationResponse decline(@PathVariable Long id) {
        return membershipService.decline(id);
    }
}
