package com.rikkei.hr.etl.service;

import com.rikkei.hr.etl.Candidate;
import com.rikkei.hr.etl.CandidateExtraction;
import com.rikkei.hr.etl.exception.InvalidCandidateDataException;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.regex.Pattern;

/**
 * Orchestrates the resume ETL pipeline: EXTRACT+TRANSFORM (LLM call) -> VALIDATE -> LOAD (save).
 *
 * <p>This class itself is deliberately never {@code @Transactional} — see {@link CandidateWriter}
 * for where and why the single transaction boundary sits.
 */
@Service
public class CandidateETLService {

    // Simple, dependency-free email shape check for the VALIDATE step. Deliberately not the same
    // instrument as Bean Validation's @Email on CandidateExtraction: that annotation only
    // constrains what the LLM's JSON is deserialized into, it is not itself enforced unless
    // something calls a Validator, so the business rule below is what actually guards the DB write.
    private static final Pattern EMAIL_REGEX =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private static final String EXTRACTION_PROMPT = """
            You are an information-extraction assistant for an HR system.

            Read the resume text below and extract the candidate's data.
            - fullName: the candidate's full name.
            - phone: the candidate's phone number, or null if not present.
            - email: the candidate's email address, or null if not present.
            - skills: a list of the candidate's technical/professional skills, or an empty list if none are mentioned.
            - yearsExperience: the candidate's total years of professional experience as a whole number.
              Estimate from the work history if not stated explicitly; use 0 if it cannot be determined.

            Do not invent information that is not present or inferable from the text.

            Resume text:
            ---
            {resumeText}
            ---

            {format}
            """;

    private final ChatModel chatModel;
    private final CandidateWriter candidateWriter;

    public CandidateETLService(ChatModel chatModel, CandidateWriter candidateWriter) {
        this.chatModel = chatModel;
        this.candidateWriter = candidateWriter;
    }

    /**
     * Runs the full pipeline and returns the persisted {@link Candidate}.
     *
     * <p>Note what is NOT wrapped in a transaction here: {@link #extract}, an outbound HTTP call
     * to the LLM provider, and {@link #validate}, pure in-memory logic. Both can run for as long
     * as they need without ever holding a database connection. Only {@link #toEntity} (a trivial
     * in-memory mapping) plus the actual {@link CandidateWriter#save} call sit inside the
     * transaction — see {@link CandidateWriter} for the full rationale.
     */
    public Candidate processResume(String resumeText) {
        CandidateExtraction extraction = extract(resumeText);
        validate(extraction);
        Candidate candidate = toEntity(extraction);
        return candidateWriter.save(candidate);
    }

    private CandidateExtraction extract(String resumeText) {
        BeanOutputConverter<CandidateExtraction> outputConverter =
                new BeanOutputConverter<>(CandidateExtraction.class);

        PromptTemplate promptTemplate = new PromptTemplate(EXTRACTION_PROMPT);
        Prompt prompt = promptTemplate.create(Map.of(
                "resumeText", resumeText,
                "format", outputConverter.getFormat()
        ));

        // No @Transactional anywhere on this call path: this is a network round-trip to the LLM
        // provider that can legitimately take several seconds, and it must not hold a pooled DB
        // connection hostage while it waits.
        String content = chatModel.call(prompt).getResult().getOutput().getText();
        return outputConverter.convert(content);
    }

    private void validate(CandidateExtraction extraction) {
        if (extraction.fullName() == null || extraction.fullName().isBlank()) {
            throw new InvalidCandidateDataException("fullName must not be blank");
        }
        if (extraction.email() == null || !EMAIL_REGEX.matcher(extraction.email()).matches()) {
            throw new InvalidCandidateDataException(
                    "email is missing or not a valid email address: " + extraction.email());
        }
        if (extraction.yearsExperience() == null || extraction.yearsExperience() < 0) {
            throw new InvalidCandidateDataException(
                    "yearsExperience must be >= 0, was: " + extraction.yearsExperience());
        }
    }

    private Candidate toEntity(CandidateExtraction extraction) {
        return new Candidate(
                extraction.fullName(),
                extraction.phone(),
                extraction.email(),
                extraction.skills(),
                extraction.yearsExperience()
        );
    }

}
