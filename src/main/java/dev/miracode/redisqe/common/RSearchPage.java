package dev.miracode.redisqe.common;

import java.util.List;

public record RSearchPage<E>(List<E> items, long total) {
}
