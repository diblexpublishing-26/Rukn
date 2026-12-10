import 'dart:io';
import 'package:intl/date_symbol_data_local.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:rukn_app/storage_vault.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
 TestWidgetsFlutterBinding.ensureInitialized();
 const native=MethodChannel('com.rukn.app/native');
 const path=MethodChannel('plugins.flutter.io/path_provider');
 late Directory root;
 setUp(() async {
   await initializeDateFormatting('en');
   root=await Directory.systemTemp.createTemp('rukn_audit_');
   TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger.setMockMethodCallHandler(path,(call) async => root.path);
 });
 tearDown(() async {
   TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger.setMockMethodCallHandler(native,null);
   TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger.setMockMethodCallHandler(path,null);
   await root.delete(recursive:true);
 });
 test('failed SAF create never returns unrelated note',() async {
   SharedPreferences.setMockInitialValues({'rukn_custom_folder_path':'content://folder/test'});
   TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger.setMockMethodCallHandler(native,(call) async {
     if(call.method=='listFolderTxtFiles') return [<String,dynamic>{'docUri':'content://file/old','title':'Old','content':'original','modifiedMs':0}];
     if(call.method=='createTreeTextFile') throw PlatformException(code:'FAIL');
     return null;
   });
   final v=StorageVaultController();await v.initializeVault();
   final created=await v.createNewNote(title:'New',initialContent:'new content');
   expect(created,isNull);
 });
 test('recovery does not overwrite a different existing file',() async {
   final d=Directory('${root.path}/Rukn_Notes');await d.create(recursive:true);
   final f=File('${d.path}/Note.txt');await f.writeAsString('NEWER',flush:true);
   SharedPreferences.setMockInitialValues({'rukn_emergency_draft_path':f.path,'rukn_emergency_draft_body':'OLDER'});
   TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger.setMockMethodCallHandler(native,(call) async => null);
   final v=StorageVaultController();await v.initializeVault();
   expect(await f.readAsString(),'NEWER');
   final backups=await v.listSafeBackupsForNote(v.notes.single);
   expect(backups.length,1);
   expect(await backups.single.file.readAsString(),'OLDER');
 });
 test('readonly external failure retains emergency recovery draft',() async {
   SharedPreferences.setMockInitialValues({});
   TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger.setMockMethodCallHandler(native,(call) async => call.method=='writeExternalFile'?'readonly':null);
   final v=StorageVaultController();await v.initializeVault();
   final n=(await v.openExternalDocument(uri:'content://doc/a',title:'External',content:'original'))!;
   await v.saveEmergencyDraft(n.file.path,'unsaved edit');
   await v.saveNoteContent(n,'unsaved edit');
   final prefs=await SharedPreferences.getInstance();
   expect(v.isExternalReadOnly(n),isTrue);
   expect(prefs.getString('rukn_emergency_draft_v2'),contains('unsaved edit'));
   expect(await n.file.readAsString(),'unsaved edit');
 });
 test('backup save failure is reported instead of false success',() async {
   SharedPreferences.setMockInitialValues({});
   TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger.setMockMethodCallHandler(native,(call) async {
     if(call.method=='saveToDownloads') throw PlatformException(code:'FAILED');
     return null;
   });
   final v=StorageVaultController();await v.initializeVault();
   await expectLater(v.exportFullVaultZip(saveToDevice:true,shareExternally:false), throwsStateError);
 });

 test('linked folder readonly is reported and draft retained',() async {
   SharedPreferences.setMockInitialValues({'rukn_custom_folder_path':'content://folder/test'});
   TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger.setMockMethodCallHandler(native,(call) async {
     if(call.method=='listFolderTxtFiles') return [<String,dynamic>{'docUri':'content://file/old','title':'Old','content':'original','modifiedMs':0}];
     if(call.method=='writeTreeTextFile') return 'readonly';
     return null;
   });
   final v=StorageVaultController();await v.initializeVault();final n=v.notes.single;
   await v.saveEmergencyDraft(n.file.path,'modified');
   await expectLater(v.saveNoteContent(n,'modified'),throwsA(isA<FileSystemException>()));
   final prefs=await SharedPreferences.getInstance();
   expect(v.notes.single.content,'original');
   expect(prefs.getString('rukn_emergency_draft_v2'),contains('modified'));
 });

 test('automatic erase backup replaces only its own backup',() async {
   SharedPreferences.setMockInitialValues({});
   TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger.setMockMethodCallHandler(native,(call) async => null);
   final v=StorageVaultController();await v.initializeVault();
   final note=(await v.createNewNote(title:'note',initialContent:'first'))!;
   await v.createSafeBackup(note,overrideContent:'manual');
   await v.saveBeforeFullErase(note,'one');await v.saveBeforeFullErase(note,'two');
   final entries=await v.listSafeBackupsForNote(note);
   expect(entries.length,2);
   final contents=await Future.wait(entries.map((e)=>e.file.readAsString()));
   expect(contents,containsAll(['manual','two']));
 });
 test('saving an older snapshot does not clear a newer emergency draft',() async {
   SharedPreferences.setMockInitialValues({});
   TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger.setMockMethodCallHandler(native,(call) async => null);
   final v=StorageVaultController();await v.initializeVault();
   final note=(await v.createNewNote(title:'note',initialContent:'a'))!;
   await v.saveEmergencyDraft(note.file.path,'newer');
   await v.saveNoteContent(note,'older');
   final prefs=await SharedPreferences.getInstance();
   expect(prefs.getString('rukn_emergency_draft_v2'),contains('newer'));
 });

}
