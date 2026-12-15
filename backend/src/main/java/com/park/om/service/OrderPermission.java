package com.park.om.service;

import com.park.om.common.ResultCode;
import com.park.om.common.enums.OrderStatus;
import com.park.om.common.exception.BusinessException;
import com.park.om.entity.MaintenanceOrder;
import com.park.om.security.LoginUser;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * 工单业务身份校验
 * <p>
 * 与接口上的 {@code @PreAuthorize} 分两层：
 * <ul>
 *   <li>接口权限（hasAuthority）：决定「这类操作你能不能调」；</li>
 *   <li>业务身份（本类）：决定「这张单你能不能操作」。</li>
 * </ul>
 * 只有两层都通过才允许执行，防止工程师 A 操作工程师 B 的工单、
 * 或管理员冒充报修人完成验收与评价。
 */
@Component
public class OrderPermission {

    public boolean isReporter(MaintenanceOrder order, LoginUser user) {
        return user != null && Objects.equals(order.getReporterId(), user.getUserId());
    }

    public boolean isOwnerEngineer(MaintenanceOrder order, LoginUser user) {
        return user != null && Objects.equals(order.getEngineerId(), user.getUserId());
    }

    /** 报修人修改报修信息：仅待审核状态 */
    public boolean canEdit(MaintenanceOrder order, LoginUser user) {
        return isReporter(order, user) && Objects.equals(order.getStatus(), OrderStatus.PENDING_AUDIT.getCode());
    }

    /** 报修人撤销：尚未进入处理流程（待审核 / 待派单） */
    public boolean canCancel(MaintenanceOrder order, LoginUser user) {
        if (!isReporter(order, user)) {
            return false;
        }
        Integer status = order.getStatus();
        return Objects.equals(status, OrderStatus.PENDING_AUDIT.getCode())
                || Objects.equals(status, OrderStatus.PENDING_DISPATCH.getCode());
    }

    /** 审核：管理员 / 园区管理员，且工单待审核 */
    public boolean canAudit(MaintenanceOrder order, LoginUser user) {
        return user != null && (user.isAdmin() || user.isManager())
                && Objects.equals(order.getStatus(), OrderStatus.PENDING_AUDIT.getCode());
    }

    /** 派单：管理员 / 园区管理员，且工单待派单或已退回 */
    public boolean canDispatch(MaintenanceOrder order, LoginUser user) {
        if (user == null || !(user.isAdmin() || user.isManager())) {
            return false;
        }
        Integer status = order.getStatus();
        return Objects.equals(status, OrderStatus.PENDING_DISPATCH.getCode())
                || Objects.equals(status, OrderStatus.RETURNED.getCode());
    }

    /** 接单 / 退回：被派单的工程师本人，且工单待接单 */
    public boolean canAccept(MaintenanceOrder order, LoginUser user) {
        return user != null && user.isEngineer() && isOwnerEngineer(order, user)
                && Objects.equals(order.getStatus(), OrderStatus.PENDING_ACCEPT.getCode());
    }

    /** 提交维修结果：被派单的工程师本人，且工单处理中 */
    public boolean canSubmit(MaintenanceOrder order, LoginUser user) {
        return user != null && user.isEngineer() && isOwnerEngineer(order, user)
                && Objects.equals(order.getStatus(), OrderStatus.PROCESSING.getCode());
    }

    /** 验收：报修人本人（管理员不能冒充），且工单待验收 */
    public boolean canVerify(MaintenanceOrder order, LoginUser user) {
        return isReporter(order, user) && Objects.equals(order.getStatus(), OrderStatus.PENDING_VERIFY.getCode());
    }

    /** 评价：报修人本人，工单已完成且未评价 */
    public boolean canEvaluate(MaintenanceOrder order, LoginUser user) {
        return isReporter(order, user)
                && Objects.equals(order.getStatus(), OrderStatus.COMPLETED.getCode())
                && !Objects.equals(order.getEvaluated(), 1);
    }

    // ---------------- 断言版本：不满足直接抛业务异常 ----------------

    public void assertCanEdit(MaintenanceOrder order, LoginUser user) {
        if (isReporter(order, user)) {
            if (!Objects.equals(order.getStatus(), OrderStatus.PENDING_AUDIT.getCode())) {
                throw new BusinessException(ResultCode.ORDER_STATUS_ERROR.getCode(),
                        "工单已进入「" + OrderStatus.labelOf(order.getStatus()) + "」，报修信息不可再修改");
            }
            return;
        }
        throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "只能修改自己提交的工单");
    }

    public void assertCanCancel(MaintenanceOrder order, LoginUser user) {
        if (!isReporter(order, user)) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "只能撤销自己提交的工单");
        }
        if (!canCancel(order, user)) {
            throw new BusinessException(ResultCode.ORDER_STATUS_ERROR.getCode(),
                    "工单已进入「" + OrderStatus.labelOf(order.getStatus()) + "」，不能撤销");
        }
    }

    public void assertCanAudit(MaintenanceOrder order, LoginUser user) {
        if (user == null || !(user.isAdmin() || user.isManager())) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "只有管理员可以审核工单");
        }
        if (!Objects.equals(order.getStatus(), OrderStatus.PENDING_AUDIT.getCode())) {
            throw new BusinessException(ResultCode.ORDER_STATUS_ERROR.getCode(),
                    "工单当前状态为「" + OrderStatus.labelOf(order.getStatus()) + "」，不能审核");
        }
    }

    public void assertCanDispatch(MaintenanceOrder order, LoginUser user) {
        if (user == null || !(user.isAdmin() || user.isManager())) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "只有管理员可以派单");
        }
        if (!canDispatch(order, user)) {
            throw new BusinessException(ResultCode.ORDER_STATUS_ERROR.getCode(),
                    "工单当前状态为「" + OrderStatus.labelOf(order.getStatus()) + "」，不能派单");
        }
    }

    public void assertCanAccept(MaintenanceOrder order, LoginUser user) {
        if (user == null || !user.isEngineer()) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "只有运维工程师可以接单");
        }
        if (!isOwnerEngineer(order, user)) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "该工单未派给你，无法操作");
        }
        if (!Objects.equals(order.getStatus(), OrderStatus.PENDING_ACCEPT.getCode())) {
            throw new BusinessException(ResultCode.ORDER_STATUS_ERROR.getCode(),
                    "工单当前状态为「" + OrderStatus.labelOf(order.getStatus()) + "」，不能接单");
        }
    }

    public void assertCanSubmit(MaintenanceOrder order, LoginUser user) {
        if (user == null || !user.isEngineer()) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "只有运维工程师可以提交维修结果");
        }
        if (!isOwnerEngineer(order, user)) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "该工单未派给你，无法操作");
        }
        if (!Objects.equals(order.getStatus(), OrderStatus.PROCESSING.getCode())) {
            throw new BusinessException(ResultCode.ORDER_STATUS_ERROR.getCode(),
                    "工单当前状态为「" + OrderStatus.labelOf(order.getStatus()) + "」，不能提交维修结果");
        }
    }

    public void assertCanVerify(MaintenanceOrder order, LoginUser user) {
        if (!isReporter(order, user)) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "只有报修人可以验收工单");
        }
        if (!Objects.equals(order.getStatus(), OrderStatus.PENDING_VERIFY.getCode())) {
            throw new BusinessException(ResultCode.ORDER_STATUS_ERROR.getCode(),
                    "工单当前状态为「" + OrderStatus.labelOf(order.getStatus()) + "」，不能验收");
        }
    }

    public void assertCanEvaluate(MaintenanceOrder order, LoginUser user) {
        if (!isReporter(order, user)) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "只有报修人可以评价工单");
        }
        if (!Objects.equals(order.getStatus(), OrderStatus.COMPLETED.getCode())) {
            throw new BusinessException(ResultCode.ORDER_STATUS_ERROR.getCode(),
                    "工单尚未完成，不能评价");
        }
        if (Objects.equals(order.getEvaluated(), 1)) {
            throw new BusinessException(ResultCode.ORDER_STATUS_ERROR.getCode(), "该工单已评价，不能重复评价");
        }
    }
}
