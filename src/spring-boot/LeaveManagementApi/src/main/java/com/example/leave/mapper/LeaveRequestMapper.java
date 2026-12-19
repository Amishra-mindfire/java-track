package com.example.leave.mapper;

import org.springframework.stereotype.Component;

import com.example.leave.dto.LeaveRequestResponse;
import com.example.leave.entity.LeaveRequest;

/**
 * Converts {@link LeaveRequest} to its DTO.
 */
@Component
public class LeaveRequestMapper {

    private final EmployeeMapper employeeMapper;

    /**
     * @param employeeMapper shows the employee and the decider in the same short form as elsewhere
     */
    public LeaveRequestMapper(EmployeeMapper employeeMapper) {
        this.employeeMapper = employeeMapper;
    }

    /**
     * @param request a leave request
     * @return what the API returns
     */
    public LeaveRequestResponse toResponse(LeaveRequest request) {
        return new LeaveRequestResponse(request.getId(), employeeMapper.toSummary(request.getEmployee()),
                request.getLeaveType(), request.getStartDate(), request.getEndDate(), request.getWorkingDays(),
                request.getReason(), request.getStatus(), employeeMapper.toSummary(request.getDecidedBy()),
                request.getDecidedAt(), request.getDecisionComment(), request.getCreatedAt());
    }
}
