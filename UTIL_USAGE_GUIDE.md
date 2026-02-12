# FTPS/SFTP Utility Classes - Usage Guide

## 概要

このプロジェクトには、FTPS（FTP over SSL/TLS）とSFTP（SSH File Transfer Protocol）の両方をサポートする汎用ユーティリティクラスが含まれています。

## パッケージ構成

```
com.example.examplespringbootsftp.util
├── FileTransferException.java  - カスタム例外クラス
├── FtpsUtil.java               - FTPSユーティリティクラス
└── SftpUtil.java               - SFTPユーティリティクラス
```

## FtpsUtil の使い方

### 基本的な使い方

```java
// 接続設定
FtpsUtil ftps = new FtpsUtil(
    "ftp.example.com",  // ホスト
    21,                 // ポート
    "username",         // ユーザー名
    "password",         // パスワード
    30000,              // タイムアウト（ミリ秒）
    true                // パッシブモード
);

// 接続
ftps.connect();

// ファイルをアップロード
ftps.uploadFile("/local/path/file.txt", "/remote/path/file.txt");

// ファイルをダウンロード
ftps.downloadFile("/remote/path/file.txt", "/local/path/downloaded.txt");

// ファイル一覧を取得
List<String> files = ftps.listFiles("/remote/directory");
for (String file : files) {
    System.out.println(file);
}

// ファイルが存在するか確認
boolean exists = ftps.fileExists("/remote/path/file.txt");

// ファイルを削除
ftps.deleteFile("/remote/path/file.txt");

// 切断
ftps.disconnect();
```

### try-with-resources を使った使い方（推奨）

```java
try (FtpsUtil ftps = new FtpsUtil("ftp.example.com", 21, "user", "pass", 30000, true)) {
    ftps.connect();
    ftps.uploadFile("/local/file.txt", "/remote/file.txt");
    // リソースは自動的にクローズされます
}
```

## SftpUtil の使い方

### パスワード認証

```java
// パスワード認証で接続
SftpUtil sftp = new SftpUtil(
    "sftp.example.com",  // ホスト
    22,                  // ポート
    "username",          // ユーザー名
    "password",          // パスワード
    30000                // タイムアウト（ミリ秒）
);

sftp.connect();

// ファイル操作
sftp.uploadFile("/local/path/file.txt", "/remote/path/file.txt");
sftp.downloadFile("/remote/path/file.txt", "/local/path/downloaded.txt");

List<String> files = sftp.listFiles("/remote/directory");
boolean exists = sftp.fileExists("/remote/path/file.txt");
sftp.deleteFile("/remote/path/file.txt");

sftp.disconnect();
```

### 公開鍵認証

```java
// 公開鍵認証で接続
SftpUtil sftp = new SftpUtil(
    "sftp.example.com",          // ホスト
    22,                          // ポート
    "username",                  // ユーザー名
    null,                        // パスワード（nullでも可）
    "/path/to/id_rsa",          // 秘密鍵のパス
    "passphrase",                // パスフレーズ（必要な場合）
    30000                        // タイムアウト（ミリ秒）
);

sftp.connect();
// ファイル操作...
sftp.disconnect();
```

### try-with-resources を使った使い方（推奨）

```java
try (SftpUtil sftp = new SftpUtil("sftp.example.com", 22, "user", "pass", 30000)) {
    sftp.connect();
    sftp.uploadFile("/local/file.txt", "/remote/file.txt");
    // リソースは自動的にクローズされます
}
```

## 設定ファイル（application.yml）

```yaml
# FTPS Configuration
ftps:
  host: localhost
  port: 21
  username: user
  password: password
  timeout: 30000
  passive-mode: true

# SFTP Configuration
sftp:
  host: localhost
  port: 22
  username: user
  password: password
  timeout: 30000
```

## エラーハンドリング

すべてのファイル操作メソッドは、エラーが発生した場合に `FileTransferException` をスローします。

```java
try {
    ftps.connect();
    ftps.uploadFile("/local/file.txt", "/remote/file.txt");
} catch (FileTransferException e) {
    System.err.println("ファイル転送エラー: " + e.getMessage());
    e.printStackTrace();
}
```

## 主な機能

### 共通機能（FTPS/SFTP）

1. **接続管理**
   - `connect()` - サーバーへの接続
   - `disconnect()` - サーバーからの切断
   - `isConnected()` - 接続状態の確認

2. **ファイル操作**
   - `uploadFile(localPath, remotePath)` - ファイルのアップロード
   - `downloadFile(remotePath, localPath)` - ファイルのダウンロード
   - `listFiles(directory)` - ファイル一覧の取得
   - `deleteFile(remotePath)` - ファイルの削除
   - `fileExists(remotePath)` - ファイル存在確認

3. **エラーハンドリング**
   - カスタム例外 `FileTransferException` による統一的なエラー処理
   - 詳細なログ出力（Lombok @Slf4j を使用）

### FTPS固有の機能

- Explicit/Implicit SSL/TLS対応
- パッシブモード/アクティブモードの切り替え
- バイナリ転送モード対応

### SFTP固有の機能

- パスワード認証
- 公開鍵認証（パスフレーズ対応）
- 認証方式の併用可能

## 依存関係

```xml
<!-- Apache Commons Net for FTPS -->
<dependency>
    <groupId>commons-net</groupId>
    <artifactId>commons-net</artifactId>
    <version>3.10.0</version>
</dependency>

<!-- Apache SSHD for SFTP -->
<dependency>
    <groupId>org.apache.sshd</groupId>
    <artifactId>sshd-core</artifactId>
    <version>2.12.1</version>
</dependency>

<dependency>
    <groupId>org.apache.sshd</groupId>
    <artifactId>sshd-sftp</artifactId>
    <version>2.12.1</version>
</dependency>
```

## テスト

プロジェクトには包括的なテストが含まれています：

- `FtpsUtilTest.java` - 11のテストケース
- `SftpUtilTest.java` - 13のテストケース

テストを実行：
```bash
mvn test
```

## 注意事項

1. **リソース管理**: try-with-resources を使用して、リソースが確実にクローズされるようにしてください
2. **セキュリティ**: パスワードや秘密鍵は安全に管理してください
3. **タイムアウト**: ネットワーク環境に応じて適切なタイムアウト値を設定してください
4. **ログ**: Lombokの @Slf4j を使用してログ出力を行っています
5. **接続チェック**: ファイル操作前に接続状態を確認してください（未接続時は例外がスローされます）

## ライセンス

このコードはプロジェクトのライセンスに従います。
