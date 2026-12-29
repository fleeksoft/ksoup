package com.fleeksoft.ksoup.benchmark;

import org.jsoup.parser.JsoupBenchmark;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Warmup;

import java.util.concurrent.TimeUnit;

// Java entry points let the JMH annotation processor generate the JVM harness.
@Warmup(iterations = 5)
@Measurement(iterations = 5, time = 1, timeUnit = TimeUnit.SECONDS)
public class ParserBenchmarks {
    @Benchmark public void ksoupParse(KsoupBenchmark state) { state.parse(); }
    @Benchmark public void ksoupSelect(KsoupBenchmark state) { state.select(); }
    @Benchmark public void jsoupParse(JsoupBenchmark state) { state.parse(); }
    @Benchmark public void jsoupSelect(JsoupBenchmark state) { state.select(); }
}
