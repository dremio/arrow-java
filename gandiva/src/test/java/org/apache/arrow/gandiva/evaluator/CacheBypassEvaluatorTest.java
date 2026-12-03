/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.apache.arrow.gandiva.evaluator;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import org.apache.arrow.gandiva.expression.TreeBuilder;
import org.apache.arrow.vector.types.pojo.ArrowType;
import org.apache.arrow.vector.types.pojo.Field;
import org.apache.arrow.vector.types.pojo.Schema;
import org.junit.jupiter.api.Test;

class CacheBypassEvaluatorTest extends BaseEvaluatorTest {

  @Test
  void projectorBypassDoesNotInsertAndPreservesWarmEntriesAtBothOptimizationLevels()
      throws Exception {
    for (boolean optimize : new boolean[] {false, true}) {
      Field input =
          Field.nullable(
              "cache_bypass_projector_" + UUID.randomUUID(), new ArrowType.Int(32, true));
      Schema schema = new Schema(List.of(input));
      var expression =
          TreeBuilder.makeExpression(
              TreeBuilder.makeFunction(
                  "add",
                  List.of(TreeBuilder.makeField(input), TreeBuilder.makeField(input)),
                  input.getType()),
              Field.nullable("result", input.getType()));
      var cachedOptions = new ConfigurationBuilder.ConfigOptions().withOptimize(optimize);
      var uncachedOptions =
          new ConfigurationBuilder.ConfigOptions().withOptimize(optimize).withCacheEnabled(false);

      assertFalse(
          Projector.tryMakeFromCache(schema, List.of(expression), cachedOptions).isPresent());
      Projector.make(schema, List.of(expression), uncachedOptions).close();
      assertFalse(
          Projector.tryMakeFromCache(schema, List.of(expression), cachedOptions).isPresent());

      Projector.make(schema, List.of(expression), cachedOptions).close();
      var warmEntry = Projector.tryMakeFromCache(schema, List.of(expression), cachedOptions);
      assertTrue(warmEntry.isPresent());
      warmEntry.orElseThrow().close();

      Projector.make(schema, List.of(expression), uncachedOptions).close();
      var warmEntryAfterBypass =
          Projector.tryMakeFromCache(schema, List.of(expression), cachedOptions);
      assertTrue(warmEntryAfterBypass.isPresent());
      warmEntryAfterBypass.orElseThrow().close();
    }
  }

  @Test
  void filterBypassDoesNotInsertAndPreservesWarmEntriesAtBothOptimizationLevels() throws Exception {
    for (boolean optimize : new boolean[] {false, true}) {
      Field input =
          Field.nullable("cache_bypass_filter_" + UUID.randomUUID(), new ArrowType.Int(32, true));
      Schema schema = new Schema(List.of(input));
      var condition =
          TreeBuilder.makeCondition(
              TreeBuilder.makeFunction(
                  "less_than",
                  List.of(TreeBuilder.makeField(input), TreeBuilder.makeLiteral(7)),
                  new ArrowType.Bool()));
      var cachedOptions = new ConfigurationBuilder.ConfigOptions().withOptimize(optimize);
      var uncachedOptions =
          new ConfigurationBuilder.ConfigOptions().withOptimize(optimize).withCacheEnabled(false);

      assertFalse(Filter.tryMakeFromCache(schema, condition, cachedOptions).isPresent());
      Filter.make(schema, condition, uncachedOptions).close();
      assertFalse(Filter.tryMakeFromCache(schema, condition, cachedOptions).isPresent());

      Filter.make(schema, condition, cachedOptions).close();
      var warmEntry = Filter.tryMakeFromCache(schema, condition, cachedOptions);
      assertTrue(warmEntry.isPresent());
      warmEntry.orElseThrow().close();

      Filter.make(schema, condition, uncachedOptions).close();
      var warmEntryAfterBypass = Filter.tryMakeFromCache(schema, condition, cachedOptions);
      assertTrue(warmEntryAfterBypass.isPresent());
      warmEntryAfterBypass.orElseThrow().close();
    }
  }
}
