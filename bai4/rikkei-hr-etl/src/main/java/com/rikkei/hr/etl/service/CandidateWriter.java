package com.rikkei.hr.etl.service;

import com.rikkei.hr.etl.Candidate;
import com.rikkei.hr.etl.CandidateRepository;
import com.rikkei.hr.etl.exception.InvalidCandidateDataException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sole transactional collaborator for the ETL pipeline.
 *
 * <p>Spring's {@code @Transactional} is implemented via a proxy wrapped around the bean: a call
 * from <b>outside</b> the bean goes through the proxy (transaction started), but a call a bean
 * makes to <b>itself</b> ({@code this.someMethod()}) bypasses the proxy entirely, so the
 * transaction advice never runs. Because {@link CandidateETLService#processResume} needs most of
 * its own work (the LLM call, then validation) to happen with NO transaction open, we can't just
 * mark one of its own methods {@code @Transactional} and call it internally — that would silently
 * do nothing. Splitting the transactional step into this separate, real Spring bean sidesteps the
 * self-invocation problem entirely (the call from the service to here is a normal inter-bean call,
 * so it always goes through the proxy) and needs no self-injection trick
 * ({@code @Autowired private CandidateETLService self}), which would otherwise require extra care
 * to avoid a circular-dependency error during bean creation. It's also easier to unit-test in
 * isolation.
 */
@Component
class CandidateWriter {

    private final CandidateRepository candidateRepository;

    CandidateWriter(CandidateRepository candidateRepository) {
        this.candidateRepository = candidateRepository;
    }

    /**
     * The ENTIRE transaction boundary for the pipeline. It intentionally starts here — not
     * around the LLM call or the validation step — and does nothing but map-then-save:
     *
     * <ul>
     *   <li><b>Connection pool usage:</b> a transaction checks out a physical connection from the
     *       (small, finite) HikariCP pool for its whole duration. An LLM round-trip can take
     *       seconds; holding a pooled connection idle for that long while waiting on OpenAI would
     *       let a handful of concurrent resume uploads exhaust the pool and stall unrelated
     *       requests. Keeping the boundary to just this method means a connection is only ever
     *       held for the duration of one INSERT.</li>
     *   <li><b>Rollback semantics:</b> validation failures throw {@link InvalidCandidateDataException}
     *       before this method is ever called, so they can't trigger a rollback here — there's
     *       nothing to roll back. The only exception that CAN occur inside this boundary is a
     *       persistence failure from {@code repository.save} itself (e.g. a unique-email
     *       constraint violation), and with a single statement in the transaction, a rollback
     *       simply undoes that one INSERT — no partial/ambiguous state is possible.</li>
     * </ul>
     */
    @Transactional
    Candidate save(Candidate candidate) {
        return candidateRepository.save(candidate);
    }

}
