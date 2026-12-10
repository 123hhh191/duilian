package com.coupletstudio.controller;

import com.coupletstudio.review.BannedWords;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** 管理员维护词库，变更在下一次文本审核读取规则时生效。 */
@RestController
@RequestMapping("/api/v1/admin/banned-words")
public class BannedWordController {
    private final BannedWords words;

    public BannedWordController(BannedWords words) { this.words = words; }

    @GetMapping
    BannedWords.Page list(@RequestParam(required = false) String keyword, @RequestParam(required = false) Boolean enabled,
                          @RequestParam(required = false) String cursor, @RequestParam(required = false) Integer limit) {
        return words.list(keyword, enabled, cursor, limit);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    BannedWords.Word create(@RequestBody ObjectNode body) { return words.create(body); }

    @PatchMapping("/{wordId}")
    BannedWords.Word patch(@PathVariable long wordId, @RequestBody ObjectNode body) { return words.patch(wordId, body); }

    @DeleteMapping("/{wordId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long wordId) { words.delete(wordId); }
}
