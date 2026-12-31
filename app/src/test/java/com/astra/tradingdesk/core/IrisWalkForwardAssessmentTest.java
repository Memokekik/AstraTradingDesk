package com.astra.tradingdesk.core;
import org.junit.Test;
import static org.junit.Assert.*;
public class IrisWalkForwardAssessmentTest {
 @Test public void highScoreRequiresAdequateSampleAndConsistentPositiveFolds(){
  IrisWalkForwardAssessment.Result r=IrisWalkForwardAssessment.assess(28,12,new int[]{7,7,7,7},new double[]{2,3,4,3},new double[]{1,1.2,.8,1.1});
  assertTrue(r.sufficientSample);assertEquals(100,r.score);assertEquals("TUTARLI ARAŞTIRMA SİNYALİ",r.label);
 }
 @Test public void weakOrSmallSamplesAreNotPromoted(){
  IrisWalkForwardAssessment.Result small=IrisWalkForwardAssessment.assess(12,8,new int[]{3,3,3,3},new double[]{2,2,2,2},new double[]{1,1,1,1});
  assertFalse(small.sufficientSample);assertEquals("YETERSİZ ÖRNEK",small.label);assertTrue(small.score<=39);
  IrisWalkForwardAssessment.Result unstable=IrisWalkForwardAssessment.assess(24,1,new int[]{6,6,6,6},new double[]{4,2,-3,-2},new double[]{1,1,4,3});
  assertTrue(unstable.sufficientSample);assertEquals(2,unstable.positiveFolds);assertEquals("ZAYIF / REVİZYON GEREKLİ",unstable.label);
 }
 @Test public void rejectsMismatchedMeasurements(){
  try{IrisWalkForwardAssessment.assess(4,0,new int[]{1},new double[]{0,1},new double[]{0});fail("Expected invalid folds");}
  catch(IllegalArgumentException expected){}
 }
}
