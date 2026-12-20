package com.finflow.core.wealth.controller;

import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.dto.SavingsReminderRequest;
import com.finflow.core.wealth.dto.SavingsReminderResponse;
import com.finflow.core.wealth.service.WealthAuthResolver;
import com.finflow.core.wealth.service.WealthReminderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/wealth/reminders")
@RequiredArgsConstructor
public class WealthReminderController {
    private final WealthAuthResolver authResolver;
    private final WealthReminderService reminderService;

    @GetMapping
    public ResponseEntity<List<SavingsReminderResponse>> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(reminderService.listReminders(user));
    }

    @PostMapping
    public ResponseEntity<SavingsReminderResponse> create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody SavingsReminderRequest request) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(reminderService.createReminder(user, request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<SavingsReminderResponse> update(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("id") UUID id,
            @Valid @RequestBody SavingsReminderRequest request) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(reminderService.updateReminder(user, id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("id") UUID id) {
        User user = authResolver.resolve(authorization);
        reminderService.deleteReminder(user, id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/test-email")
    public ResponseEntity<Map<String, String>> sendTest(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("id") UUID id) {
        User user = authResolver.resolve(authorization);
        reminderService.sendTestReminder(user, id);
        return ResponseEntity.ok(Map.of("message", "Đã gửi email nhắc thử nghiệm tới " + user.getEmail() + "!"));
    }
}
