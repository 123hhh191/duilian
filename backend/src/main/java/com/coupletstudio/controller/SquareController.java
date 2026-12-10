package com.coupletstudio.controller;

import com.coupletstudio.account.Accounts;
import com.coupletstudio.work.Square;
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

    @GetMapping("/square/works")
    Square.Page<Square.Work> list(Principal principal, @RequestParam(required = false) String cursor,
                                 @RequestParam(required = false) Integer limit) {
        return square.list(actor(principal), cursor, limit);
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

    private long actor(Principal principal) {
        return accounts.activeId(principal.getName());
    }

    record CommentInput(@NotBlank String body) {}
}
