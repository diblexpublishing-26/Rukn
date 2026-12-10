import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:rukn_app/gulf_themes.dart';
void main(){
 double ratio(Color a,Color b){final x=a.computeLuminance(),y=b.computeLuminance();return ((x>y?x:y)+.05)/((x<y?x:y)+.05);}
 test('theme reading text and primary button color contrasts',(){
  expect(GulfThemes.allThemes.length,15);
  for(final t in GulfThemes.allThemes){
   expect(ratio(t.textMain(false),t.paper(false)),greaterThanOrEqualTo(4.5),reason:'${t.name} day text');
   expect(ratio(t.textSub(false),t.paper(false)),greaterThanOrEqualTo(4.5),reason:'${t.name} day secondary');
   expect(ratio(t.textMain(true),t.paper(true)),greaterThanOrEqualTo(4.5),reason:'${t.name} night text');
   expect(ratio(t.textSub(true),t.paper(true)),greaterThanOrEqualTo(4.5),reason:'${t.name} night secondary');
   expect(ratio(Colors.white,t.primary),greaterThanOrEqualTo(4.5),reason:'${t.name} primary button');
  }
 });
}
