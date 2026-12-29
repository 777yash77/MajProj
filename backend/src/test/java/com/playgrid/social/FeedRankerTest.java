package com.playgrid.social;

import com.playgrid.social.domain.FeedRanker;
import com.playgrid.social.domain.FeedRanker.Signal;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FeedRankerTest {
    private final FeedRanker ranker = new FeedRanker(12,18,8,3,4,6,24,9);

    @Test
    void balancesRepeatedAuthorAndSportWithRelevantLocalContent() {
        var local = new Signal("A","CRICKET",true,true,true,true,true,true,1);
        var repeated = new Signal("A","CRICKET",true,true,true,true,true,true,2);
        var other = new Signal("B","FOOTBALL",true,false,true,true,false,true,1);
        var older = new Signal("C","FOOTBALL",false,false,false,true,false,false,60);
        var page = List.of(older,repeated,local,other);
        var ranked = ranker.rank(page,s -> s);
        assertEquals(local,ranked.get(0));
        assertEquals(other,ranked.get(1));
        assertEquals(page.size(),ranked.stream().distinct().count());
        assertEquals(older,page.get(0));
    }
}
