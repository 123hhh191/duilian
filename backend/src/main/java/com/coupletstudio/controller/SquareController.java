package com.coupletstudio.controller;

import com.coupletstudio.account.Accounts;
import com.coupletstudio.work.Square;
import com.coupletstudio.work.WorkCategory;
import com.coupletstudio.work.WorkTags;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** 广场接口以当前公开快照为入口，用户访问范围由会话确定。 */
@RestController
@RequestMapping("/api/v1")
public class SquareController {
    private final Accounts accounts;
    private final Square square;

    public SquareController(Accounts accounts, Square square) {
        this.accounts = accounts;
        this.square = square;
    }

    @GetMapping("/profile/connections")
    Square.Page<Square.Person> connections(Principal principal, @RequestParam Square.ConnectionType type,
            @RequestParam(defaultValue = "") String query, @RequestParam(required = false) Long after,
            @RequestParam(required = false) Integer limit) {
        return square.connections(actor(principal), type, query, after, limit);
    }

    @GetMapping("/authors/{authorId}")
    Square.AuthorProfile author(Principal principal, @PathVariable long authorId) {
        return square.authorProfile(actor(principal), authorId);
    }

    @GetMapping("/authors/{authorId}/works")
    Square.Page<Square.Work> authorWorks(Principal principal, @PathVariable long authorId,
            @RequestParam(required = false) String cursor, @RequestParam(required = false) Integer limit) {
        return square.authorWorks(actor(principal), authorId, cursor, limit);
    }

    @GetMapping("/profile/stats")
    Square.ProfileStats profileStats(Principal principal) {
        return square.profileStats(actor(principal));
    }

    @GetMapping("/square/categories")
    WorkCategory[] categories() { return WorkCategory.values(); }

    /** 按公开范围、标签及搜索词分页返回广场卡片，后续页沿用同一组筛选条件。 */
    @GetMapping("/square/works")
    Square.Page<Square.Work> list(Principal principal, @RequestParam(required = false) String cursor,
                                 @RequestParam(required = false) Integer limit,
                                 @RequestParam(defaultValue = "ALL") Square.Feed feed,
                                 @RequestParam(required = false) WorkCategory category,
                                 @RequestParam(required = false) WorkTags.Meaning meaning,
                                 @RequestParam(required = false) WorkTags.Form form,
                                 @RequestParam(required = false) WorkTags.Animal animal,
                                 @RequestParam(defaultValue = "LATEST") Square.Order sort,
                                 @RequestParam(defaultValue = "") String query) {
        return square.list(actor(principal), cursor, limit, feed, category, meaning, form, animal, sort, query);
    }

    @GetMapping("/square/works/{workId}")
    Square.Work detail(Principal principal, @PathVariable long workId) {
        return square.detail(actor(principal), workId);
    }

    @PutMapping("/square/works/{workId}/like")
    Square.Like like(Principal principal, @PathVariable long workId) {
        return square.setLike(actor(principal), workId, true);
    }

    @DeleteMapping("/square/works/{workId}/like")
    Square.Like unlike(Principal principal, @PathVariable long workId) {
        return square.setLike(actor(principal), workId, false);
    }

    @GetMapping("/square/works/{workId}/comments")
    Square.Page<Square.Comment> comments(@PathVariable long workId, @RequestParam(required = false) String cursor,
                                        @RequestParam(required = false) Integer limit) {
        return square.comments(workId, cursor, limit);
    }

    @PostMapping("/square/works/{workId}/comments")
    @ResponseStatus(HttpStatus.ACCEPTED)
    Square.PostedComment comment(Principal principal, @PathVariable long workId, @Valid @RequestBody CommentInput input) {
        return square.addComment(actor(principal), workId, input.body());
    }

    @DeleteMapping("/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(Principal principal, @PathVariable long commentId) {
        square.deleteComment(actor(principal), commentId);
    }

    @PutMapping("/authors/{authorId}/follow")
    Square.Follow follow(Principal principal, @PathVariable long authorId) {
        return square.setFollow(actor(principal), authorId, true);
    }

    @DeleteMapping("/authors/{authorId}/follow")
    Square.Follow unfollow(Principal principal, @PathVariable long authorId) {
        return square.setFollow(actor(principal), authorId, false);
    }

    private long actor(Principal principal) {
        return accounts.activeId(principal.getName());
    }

    record CommentInput(@NotBlank String body) {}
}
