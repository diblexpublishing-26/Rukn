import 'package:flutter_test/flutter_test.dart';
import 'package:rukn_app/smart_arabic_engine.dart';
void main(){
 test('Arabic search ignores diacritics and matches mixed case',(){expect(SmartArabicEngine.smartContains('مَرْحَبًا Flutter','مرحبا flutter'),true);});
 test('numbers preserve nonnumeric characters',(){expect(SmartArabicEngine.toArabicIndicDigits('abc 123'), 'abc ١٢٣');expect(SmartArabicEngine.toWesternDigits('س ١٢٣'),'س 123');});
 test('format punctuation without inserting group markers',(){expect(SmartArabicEngine.autoFormatArabicText('مرحبا ،عالم'), 'مرحبا، عالم'); expect(SmartArabicEngine.autoFormatArabicText('hello ,world!test'), 'hello, world! test');});
}
