package com.virtualca.dto.accounting.banking;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class BankMatchSuggestionResponse {
    private BookEntryCandidateResponse bookEntry;
    private BigDecimal suggestedMatchAmount;
    private int score;
    private List<String> matchReasons = new ArrayList<>();

    public BookEntryCandidateResponse getBookEntry() { return bookEntry; }
    public void setBookEntry(BookEntryCandidateResponse bookEntry) { this.bookEntry = bookEntry; }
    public BigDecimal getSuggestedMatchAmount() { return suggestedMatchAmount; }
    public void setSuggestedMatchAmount(BigDecimal suggestedMatchAmount) { this.suggestedMatchAmount = suggestedMatchAmount; }
    public int getScore() { return score; }
    public void setScore(int score) { this.score = score; }
    public List<String> getMatchReasons() { return matchReasons; }
    public void setMatchReasons(List<String> matchReasons) { this.matchReasons = matchReasons != null ? matchReasons : new ArrayList<>(); }
}
