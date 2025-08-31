package dev.miracode.redisqe.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class RPaginationRequestDto {
  protected Integer offset = 0;
  protected Integer limit = 10;
}
