package com.rikkei.hr.etl.controller;

import com.rikkei.hr.etl.Candidate;
import com.rikkei.hr.etl.exception.InvalidCandidateDataException;
import com.rikkei.hr.etl.service.CandidateETLService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/candidates")
public class CandidateController {

    private final CandidateETLService candidateETLService;

    public CandidateController(CandidateETLService candidateETLService) {
        this.candidateETLService = candidateETLService;
    }

    @PostMapping(path = "/parse", consumes = MediaType.TEXT_PLAIN_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public Candidate parse(@RequestBody String resumeText) {
        return candidateETLService.processResume(resumeText);
    }

    // Translates a failed VALIDATE step into a 400 instead of letting it fall through to the
    // default 500 handler, since a bad/incomplete resume extraction is a client-input problem,
    // not a server fault.
    @ExceptionHandler(InvalidCandidateDataException.class)
    public ResponseEntity<String> handleInvalidCandidateData(InvalidCandidateDataException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ex.getMessage());
    }

}
