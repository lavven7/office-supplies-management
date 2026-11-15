package com.lavven777.officesupplies.global.handler;

import com.lavven777.officesupplies.global.exception.BusinessException;
import com.lavven777.officesupplies.global.exception.ErrorCode;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

@ControllerAdvice
@Controller
public class GlobalExceptionHandler {

    @ExceptionHandler(org.springframework.dao.OptimisticLockingFailureException.class)
    public String handleConcurrentUpdate(Model model, HttpServletResponse response) {
        response.setStatus(409);
        model.addAttribute("errorCode", 409);
        model.addAttribute("errorMessage", "다른 사용자가 먼저 처리했습니다. 새로고침 후 현재 상태를 확인해 주세요.");
        return "error/business-error";
    }

    @ExceptionHandler(BusinessException.class)
    public String handleBusinessException(BusinessException e, Model model, HttpServletResponse response) {
        ErrorCode errorCode = e.getErrorCode();
        response.setStatus(errorCode.getStatus());

        model.addAttribute("errorCode", errorCode.getStatus());
        model.addAttribute("errorMessage", errorCode.getMessage());

        return "error/business-error";
    }
}
