package com.coupletstudio.work;

import com.coupletstudio.persistence.GeneratedId;
import com.coupletstudio.review.TextReview;
import com.coupletstudio.review.AcceptedReviews;
import com.coupletstudio.web.ApiException;
import java.math.BigInteger;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** 公开指针只指向已通过入库审核的不可变作品修订。 */
@Service
public class Publications {
    private final PublicationMapper publications;
    private final DraftMapper drafts;
    private final TextReview review;
    private final AcceptedReviews acceptedReviews;
    private final TransactionTemplate transactions;

    public Publications(PublicationMapper publications, DraftMapper drafts, TextReview review, AcceptedReviews acceptedReviews,
                        TransactionTemplate transactions) {
        this.publications = publications;
        this.drafts = drafts;
        this.review = review;
        this.acceptedReviews = acceptedReviews;
        this.transactions = transactions;
    }

    public Submission publish(long actor, long work, String version) {
        var before = publications.owned(actor, work).orElseThrow(PersonalWorks::missing);
        assertPublishable(before);
        var draft = drafts.findOwned(actor, work).orElseThrow(PersonalWorks::missing);
        if (!Objects.equals(before.draftRevisionId(), draft.revisionId())) throw PersonalWorks.versionConflict();
        requireVersion(draft, version);
        boolean needsReview = draft.textCheckedAt() == null || draft.tags() == null;
        var category = needsReview ? review.requirePass(actor, work, TextReview.Scope.PUBLICATION, draft.input().reviewFields())
                : draft.tags();
        return transactions.execute(status -> {
            var locked = lockOwned(actor, work);
            assertPublishable(locked);
            if (!Objects.equals(locked.draftRevisionId(), draft.revisionId())) throw PersonalWorks.versionConflict();
            if (!locked.publicationGeneration().equals(before.publicationGeneration())) {
                throw new ApiException(HttpStatus.CONFLICT, "PUBLICATION_CHANGED", "作品已撤回或发布状态已变更，请刷新后重试。");
            }
            var current = drafts.findOwned(actor, work).orElseThrow(PersonalWorks::missing);
            if (needsReview) drafts.noteChecked(draft.revisionId(), category);
            if (locked.publicSubmissionId() != null && Objects.equals(locked.publicSubmissionId(), current.latestSubmissionId())
                    && Objects.equals(draft.revisionNo(), current.submittedRevisionNo())) {
                return new Submission(locked.publicSubmissionId().toString(), version, "APPROVED");
            }
            return expose(locked, draft.revisionId(), draft.revisionNo());
        });
    }

    public void withdraw(long actor, long work) {
        transactions.executeWithoutResult(status -> {
            var locked = lockOwned(actor, work);
            // 即使仍在首次审核中，显式撤回也令此前读取的发布代次失效。
            publications.withdraw(locked.id());
        });
    }

    PublicationMapper.State lockOwned(long actor, long work) {
        return publications.lockOwned(actor, work).orElseThrow(PersonalWorks::missing);
    }

    void exposeEditedRevision(PublicationMapper.State locked, long revision, BigInteger number) {
        if (locked.publishRequested() && !locked.publicationRestricted()) expose(locked, revision, number);
    }

    private Submission expose(PublicationMapper.State locked, long revision, BigInteger revisionNo) {
        String type = locked.publicSubmissionId() != null ? "EDIT"
                : locked.latestSubmissionId() == null ? "INITIAL" : "REPUBLISH";
        var id = new GeneratedId();
        BigInteger number = publications.lastNumber(locked.id()).add(BigInteger.ONE);
        publications.submit(locked.id(), revision, number, locked.publicationGeneration(), type, id);
        acceptedReviews.submission(id.getId());
        publications.expose(locked.id(), id.getId());
        return new Submission(id.getId().toString(), revisionNo.toString(), "APPROVED");
    }

    private static void assertPublishable(PublicationMapper.State state) {
        if (state.publicationRestricted()) {
            throw new ApiException(HttpStatus.CONFLICT, "PUBLICATION_RESTRICTED", "作品当前受到发布限制。");
        }
    }

    static void requireVersion(DraftMapper.Row row, String expected) {
        if (expected == null || !expected.matches("[1-9][0-9]{0,19}")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "请提供当前草稿版本号。");
        }
        if (!row.revisionNo().toString().equals(expected)) throw PersonalWorks.versionConflict();
    }

    public record Submission(String submissionId, String draftVersion, String reviewStatus) {}
}
