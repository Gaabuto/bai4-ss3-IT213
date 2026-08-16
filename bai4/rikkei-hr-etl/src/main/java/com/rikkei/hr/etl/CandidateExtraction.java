package com.rikkei.hr.etl;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import java.util.List;

/**
 * Raw candidate data as extracted (e.g. by an LLM) from a source document,
 * before it is persisted as a {@link Candidate}.
 */
public record CandidateExtraction(
        @NotBlank String fullName,
        String phone,
        @Email String email,
        List<String> skills,
        @Min(0) Integer yearsExperience
) {

    public CandidateExtraction {
        skills = skills == null ? List.of() : List.copyOf(skills);
    }

}
