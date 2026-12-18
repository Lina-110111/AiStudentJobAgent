package com.campus.jobagent.modules.user.vo;

import java.util.List;

public record UserScopeOptionsView(
        List<ScopeOptionView> classes,
        List<ScopeOptionView> colleges,
        List<ScopeOptionView> companies
) {
    public UserScopeOptionsView {
        classes = classes == null ? List.of() : List.copyOf(classes);
        colleges = colleges == null ? List.of() : List.copyOf(colleges);
        companies = companies == null ? List.of() : List.copyOf(companies);
    }
}
