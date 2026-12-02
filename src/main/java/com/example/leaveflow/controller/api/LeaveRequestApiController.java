package com.example.leaveflow.controller.api;

import com.example.leaveflow.dto.LeaveBalanceDto;
import com.example.leaveflow.dto.LeaveRequestForm;
import com.example.leaveflow.dto.api.LeaveRequestResponseDto;
import com.example.leaveflow.dto.api.ReviewRequestDto;
import com.example.leaveflow.entity.LeaveRequest;
import com.example.leaveflow.security.CustomUserDetails;
import com.example.leaveflow.service.LeaveService;
import com.example.leaveflow.service.UserService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class LeaveRequestApiController {

    private final LeaveService leaveService;
    private final UserService userService;

    public LeaveRequestApiController(LeaveService leaveService, UserService userService) {
        this.leaveService = leaveService;
        this.userService = userService;
    }

    private Long resolveUserId(CustomUserDetails userDetails, Authentication authentication) {
        if (userDetails != null) {
            return userDetails.getId();
        }
        return userService.getByEmail(authentication.getName()).getId();
    }

    private boolean isManager(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_MANAGER") || a.getAuthority().equals("ROLE_ADMIN"));
    }

    @GetMapping("/balances/my")
    public ResponseEntity<List<LeaveBalanceDto>> getMyBalances(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Authentication authentication) {
        Long userId = resolveUserId(userDetails, authentication);
        return ResponseEntity.ok(leaveService.getEmployeeBalances(userId));
    }

    @GetMapping("/leave-requests/my")
    public ResponseEntity<Page<LeaveRequestResponseDto>> getMyRequests(
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Authentication authentication) {

        Long userId = resolveUserId(userDetails, authentication);
        Pageable pageable = PageRequest.of(Math.max(0, page), size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<LeaveRequest> requestPage = leaveService.getEmployeeRequestsPaged(userId, pageable);

        Page<LeaveRequestResponseDto> dtoPage = requestPage.map(LeaveRequestResponseDto::new);
        return ResponseEntity.ok(dtoPage);
    }

    @PostMapping("/leave-requests")
    public ResponseEntity<LeaveRequestResponseDto> submitLeaveRequest(
            @Valid @RequestBody LeaveRequestForm form,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Authentication authentication) {

        Long userId = resolveUserId(userDetails, authentication);
        LeaveRequest created = leaveService.createLeaveRequest(userId, form);
        return ResponseEntity.status(HttpStatus.CREATED).body(new LeaveRequestResponseDto(created));
    }

    @GetMapping("/leave-requests/{id}")
    public ResponseEntity<LeaveRequestResponseDto> getRequestById(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Authentication authentication) {

        Long userId = resolveUserId(userDetails, authentication);
        boolean manager = isManager(authentication);

        LeaveRequest request = leaveService.getRequestDetails(id, userId, manager);
        return ResponseEntity.ok(new LeaveRequestResponseDto(request));
    }

    @PostMapping("/leave-requests/{id}/cancel")
    public ResponseEntity<LeaveRequestResponseDto> cancelRequest(
            @PathVariable("id") Long id,
            @RequestParam(value = "reason", required = false) String reason,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Authentication authentication) {

        Long userId = resolveUserId(userDetails, authentication);
        boolean manager = isManager(authentication);

        LeaveRequest cancelled = leaveService.cancelRequest(id, userId, reason, manager);
        return ResponseEntity.ok(new LeaveRequestResponseDto(cancelled));
    }

    @GetMapping("/leave-requests/pending")
    @PreAuthorize("hasAnyRole('MANAGER', 'ADMIN')")
    public ResponseEntity<List<LeaveRequestResponseDto>> getPendingRequests() {
        List<LeaveRequest> pending = leaveService.getPendingRequests();
        List<LeaveRequestResponseDto> dtos = pending.stream()
                .map(LeaveRequestResponseDto::new)
                .collect(Collectors.toList());
        return ResponseEntity.ok(dtos);
    }

    @PostMapping("/leave-requests/{id}/review")
    @PreAuthorize("hasAnyRole('MANAGER', 'ADMIN')")
    public ResponseEntity<LeaveRequestResponseDto> reviewRequest(
            @PathVariable("id") Long id,
            @Valid @RequestBody ReviewRequestDto reviewDto,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Authentication authentication) {

        Long managerId = resolveUserId(userDetails, authentication);
        LeaveRequest result;

        if (reviewDto.getAction() == ReviewRequestDto.ReviewAction.APPROVE) {
            result = leaveService.approveRequest(id, managerId, reviewDto.getManagerComment());
        } else {
            result = leaveService.rejectRequest(id, managerId, reviewDto.getManagerComment());
        }

        return ResponseEntity.ok(new LeaveRequestResponseDto(result));
    }
}
