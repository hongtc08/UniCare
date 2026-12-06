package com.unicare.application.service;

import com.unicare.application.dto.request.BroadcastNotificationRequest;
import com.unicare.application.dto.response.BroadcastNotificationResponse;

import java.util.List;

public interface BroadcastNotificationService {

    List<BroadcastNotificationResponse> getAllBroadcasts(String currentUsername);

    BroadcastNotificationResponse getBroadcastById(Long id, String currentUsername);

    BroadcastNotificationResponse createBroadcast(BroadcastNotificationRequest request, String currentUsername);

    BroadcastNotificationResponse updateBroadcast(Long id, BroadcastNotificationRequest request, String currentUsername);
}
