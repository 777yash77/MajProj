package com.playgrid.social.domain;

import java.util.*;

/** Reorder only one keyset page so a changing score never moves a post across the cursor. */
public record FeedRanker(int interest, int following, int district, int state, int activity,
                         int interaction, int repeatedAuthor, int repeatedSport) {
    public record Signal(String author, String sport, boolean selected, boolean follows, boolean local,
                         boolean regional, boolean active, boolean engaged, long ageHours) {}

    public int score(Signal s) {
        return (s.selected ? interest : 0) + (s.follows ? following : 0) +
                (s.local ? district : s.regional ? state : 0) + (s.active ? activity : 0) +
                (s.engaged ? interaction : 0) + (int)Math.max(0,24-Math.max(0,s.ageHours));
    }

    public <T> List<T> rank(List<T> page, java.util.function.Function<T,Signal> signals) {
        var pool = new ArrayList<>(page);
        var result = new ArrayList<T>();
        var authors = new HashMap<String,Integer>();
        var sports = new HashMap<String,Integer>();
        while (!pool.isEmpty()) {
            T best = Collections.max(pool, Comparator.comparingInt(item -> {
                Signal s = signals.apply(item);
                return score(s) - repeatedAuthor * authors.getOrDefault(s.author,0)
                        - repeatedSport * sports.getOrDefault(s.sport,0);
            }));
            var chosen = signals.apply(best);
            authors.merge(chosen.author,1,Integer::sum);
            sports.merge(chosen.sport,1,Integer::sum);
            result.add(best);
            pool.remove(best);
        }
        return result;
    }
}
