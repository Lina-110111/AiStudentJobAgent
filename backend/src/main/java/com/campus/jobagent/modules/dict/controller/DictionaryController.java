package com.campus.jobagent.modules.dict.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.dict.dto.DictItemRequest;
import com.campus.jobagent.modules.dict.dto.DictStatusRequest;
import com.campus.jobagent.modules.dict.dto.DictTypeRequest;
import com.campus.jobagent.modules.dict.service.DictionaryService;
import com.campus.jobagent.modules.dict.vo.DictionaryTypeView;
import com.campus.jobagent.modules.dict.vo.DictionaryView;
import com.campus.jobagent.security.JwtPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class DictionaryController {

    private final DictionaryService dictionaryService;

    public DictionaryController(DictionaryService dictionaryService) {
        this.dictionaryService = dictionaryService;
    }

    @GetMapping("/dictionaries/page")
    @PreAuthorize("hasAuthority('api.dict.page')")
    public Result<PageResult<DictionaryTypeView>> page(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status) {
        return Result.ok(dictionaryService.page(page, size, keyword, status));
    }

    @GetMapping("/dictionaries/{dictCode}")
    @PreAuthorize("hasAuthority('api.dict.read')")
    public Result<DictionaryView> runtime(@PathVariable String dictCode) {
        return Result.ok(dictionaryService.runtime(dictCode));
    }

    @PostMapping("/dictionaries")
    @PreAuthorize("hasAuthority('api.dict.create')")
    public Result<DictionaryView> createType(
            @Valid @RequestBody DictTypeRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok("字典创建成功", dictionaryService.createType(
                request, principal.userId(), clientIp(servletRequest), userAgent(servletRequest)));
    }

    @PutMapping("/dictionaries/{dictCode}")
    @PreAuthorize("hasAuthority('api.dict.update')")
    public Result<DictionaryView> updateType(
            @PathVariable String dictCode,
            @Valid @RequestBody DictTypeRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok("字典更新成功", dictionaryService.updateType(
                dictCode, request, principal.userId(),
                clientIp(servletRequest), userAgent(servletRequest)));
    }

    @PutMapping("/dictionaries/{dictCode}/status")
    @PreAuthorize("hasAuthority('api.dict.status')")
    public Result<DictionaryView> updateStatus(
            @PathVariable String dictCode,
            @Valid @RequestBody DictStatusRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok("字典状态更新成功", dictionaryService.updateTypeStatus(
                dictCode, request.status(), principal.userId(),
                clientIp(servletRequest), userAgent(servletRequest)));
    }

    @GetMapping("/dictionaries/{dictCode}/items")
    @PreAuthorize("hasAuthority('api.dict.items')")
    public Result<DictionaryView> items(
            @PathVariable String dictCode,
            @RequestParam(defaultValue = "true") boolean includeDisabled) {
        return Result.ok(dictionaryService.items(dictCode, includeDisabled));
    }

    @PostMapping("/dictionaries/{dictCode}/items")
    @PreAuthorize("hasAuthority('api.dict.item.create')")
    public Result<DictionaryView> createItem(
            @PathVariable String dictCode,
            @Valid @RequestBody DictItemRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok("字典项创建成功", dictionaryService.createItem(
                dictCode, request, principal.userId(),
                clientIp(servletRequest), userAgent(servletRequest)));
    }

    @PutMapping("/dictionary-items/{id}")
    @PreAuthorize("hasAuthority('api.dict.item.update')")
    public Result<DictionaryView> updateItem(
            @PathVariable Long id,
            @Valid @RequestBody DictItemRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok("字典项更新成功", dictionaryService.updateItem(
                id, request, principal.userId(),
                clientIp(servletRequest), userAgent(servletRequest)));
    }

    @DeleteMapping("/dictionary-items/{id}")
    @PreAuthorize("hasAuthority('api.dict.item.delete')")
    public Result<Void> deleteItem(
            @PathVariable Long id,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        JwtPrincipal principal = requirePrincipal(authentication);
        dictionaryService.deleteItem(
                id, principal.userId(), clientIp(servletRequest), userAgent(servletRequest));
        return Result.ok("字典项已删除", null);
    }

    private JwtPrincipal requirePrincipal(Authentication authentication) {
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof JwtPrincipal principal
                && principal.userId() != null) {
            return principal;
        }
        throw new BizException(ResultCode.UNAUTHORIZED);
    }

    private String clientIp(HttpServletRequest request) {
        return request.getRemoteAddr();
    }

    private String userAgent(HttpServletRequest request) {
        String value = request.getHeader(HttpHeaders.USER_AGENT);
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= 500 ? trimmed : trimmed.substring(0, 500);
    }
}
