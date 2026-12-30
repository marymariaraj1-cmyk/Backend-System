package com.billing.controller;

import com.billing.dto.ApiResponse;
import com.billing.entity.GroupMaster;
import com.billing.service.GroupMasterService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Group Master (admin only, enforced in SecurityConfig).
 *
 * <p>Groups can be added and renamed but never deleted: deleting a group would
 * orphan every client and every group-scoped row.</p>
 */
@RestController
@RequestMapping("/api/groups")
public class GroupMasterController {

    private static final Logger logger = LoggerFactory.getLogger(GroupMasterController.class);

    private final GroupMasterService groupMasterService;

    public GroupMasterController(GroupMasterService groupMasterService) {
        this.groupMasterService = groupMasterService;
    }

    @GetMapping("/list")
    public ResponseEntity<ApiResponse<List<GroupMaster>>> getAllGroups() {
        return ResponseEntity.ok(ApiResponse.success("OK", groupMasterService.getAllGroups()));
    }

    @PostMapping("/save")
    public ResponseEntity<ApiResponse<GroupMaster>> saveGroup(@RequestBody GroupMaster groupMaster) {
        logger.info("saveGroup: groupId={}, groupName={}", groupMaster.getGroupId(), groupMaster.getGroupName());
        GroupMaster saved = groupMasterService.saveGroup(groupMaster);
        return ResponseEntity.ok(ApiResponse.success("Group saved successfully", saved));
    }
}
