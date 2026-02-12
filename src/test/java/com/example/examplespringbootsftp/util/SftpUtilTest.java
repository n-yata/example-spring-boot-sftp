package com.example.examplespringbootsftp.util;

import org.apache.sshd.server.SshServer;
import org.apache.sshd.server.keyprovider.SimpleGeneratorHostKeyProvider;
import org.apache.sshd.sftp.server.SftpSubsystemFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SftpUtilのテストクラス
 */
class SftpUtilTest {

    private static SshServer sshServer;
    private static final int TEST_PORT = 2222;
    private static final String TEST_USERNAME = "testuser";
    private static final String TEST_PASSWORD = "testpass";
    private static final String TEST_HOST = "localhost";
    
    @TempDir
    static Path tempServerDir;
    
    private SftpUtil sftpUtil;

    @BeforeAll
    static void setUpServer() throws IOException {
        // SSHサーバーのセットアップ
        sshServer = SshServer.setUpDefaultServer();
        sshServer.setPort(TEST_PORT);
        
        // ホストキーの設定
        Path hostKeyFile = tempServerDir.resolve("hostkey.ser");
        sshServer.setKeyPairProvider(new SimpleGeneratorHostKeyProvider(hostKeyFile));
        
        // パスワード認証の設定
        sshServer.setPasswordAuthenticator((username, password, session) -> 
            TEST_USERNAME.equals(username) && TEST_PASSWORD.equals(password)
        );
        
        // SFTPサブシステムの設定
        sshServer.setSubsystemFactories(Collections.singletonList(new SftpSubsystemFactory()));
        
        // ファイルシステムの設定 - VirtualFileSystemFactoryを使用
        sshServer.setFileSystemFactory(new org.apache.sshd.common.file.virtualfs.VirtualFileSystemFactory(tempServerDir));
        
        sshServer.start();
    }

    @AfterAll
    static void tearDownServer() throws IOException {
        if (sshServer != null && sshServer.isOpen()) {
            sshServer.stop();
        }
    }

    @BeforeEach
    void setUp() {
        sftpUtil = new SftpUtil(TEST_HOST, TEST_PORT, TEST_USERNAME, TEST_PASSWORD, 10000);
    }

    @Test
    void testConnect_Success() {
        // 接続テスト
        assertDoesNotThrow(() -> sftpUtil.connect());
        assertTrue(sftpUtil.isConnected());
        sftpUtil.disconnect();
    }

    @Test
    void testConnect_Failure_WrongPassword() {
        // 間違ったパスワードで接続
        SftpUtil wrongUtil = new SftpUtil(TEST_HOST, TEST_PORT, TEST_USERNAME, "wrongpass", 10000);
        
        assertThrows(FileTransferException.class, () -> wrongUtil.connect());
        assertFalse(wrongUtil.isConnected());
    }

    @Test
    void testDisconnect() {
        // 切断テスト
        sftpUtil.connect();
        assertTrue(sftpUtil.isConnected());
        
        sftpUtil.disconnect();
        assertFalse(sftpUtil.isConnected());
    }

    @Test
    void testUploadFile(@TempDir Path tempTestDir) throws IOException {
        // ファイルアップロードテスト
        sftpUtil.connect();
        
        // テストファイルを作成
        Path localFile = tempTestDir.resolve("upload_test.txt");
        Files.writeString(localFile, "This is a test file for upload.");
        
        // アップロード（相対パスを使用）
        String remoteFilePath = "/upload_test.txt";
        assertDoesNotThrow(() -> sftpUtil.uploadFile(localFile.toString(), remoteFilePath));
        
        // アップロードされたことを確認（実際のファイルシステムで確認）
        Path uploadedFile = tempServerDir.resolve("upload_test.txt");
        assertTrue(Files.exists(uploadedFile));
        
        sftpUtil.disconnect();
    }

    @Test
    void testDownloadFile(@TempDir Path tempTestDir) throws IOException {
        // ファイルダウンロードテスト
        sftpUtil.connect();
        
        // サーバー上にテストファイルを作成
        Path remoteFile = tempServerDir.resolve("download_test.txt");
        String testContent = "Test content for download.";
        Files.writeString(remoteFile, testContent);
        
        // ダウンロード（相対パスを使用）
        Path downloadedFile = tempTestDir.resolve("downloaded_test.txt");
        assertDoesNotThrow(() -> sftpUtil.downloadFile("/download_test.txt", downloadedFile.toString()));
        
        // 内容を確認
        assertTrue(Files.exists(downloadedFile));
        String downloadedContent = Files.readString(downloadedFile);
        assertEquals(testContent, downloadedContent);
        
        sftpUtil.disconnect();
    }

    @Test
    void testListFiles(@TempDir Path tempTestDir) throws IOException {
        // ファイル一覧取得テスト
        sftpUtil.connect();
        
        // サーバー上に複数のテストファイルを作成
        Path file1 = tempServerDir.resolve("list_test1.txt");
        Path file2 = tempServerDir.resolve("list_test2.txt");
        Files.writeString(file1, "File 1");
        Files.writeString(file2, "File 2");
        
        // ファイル一覧を取得（相対パスを使用）
        List<String> files = sftpUtil.listFiles("/");
        
        // 少なくとも2つのファイルが含まれていることを確認
        assertTrue(files.size() >= 2);
        assertTrue(files.contains("list_test1.txt"));
        assertTrue(files.contains("list_test2.txt"));
        
        sftpUtil.disconnect();
    }

    @Test
    void testDeleteFile(@TempDir Path tempTestDir) throws IOException {
        // ファイル削除テスト
        sftpUtil.connect();
        
        // サーバー上にテストファイルを作成
        Path remoteFile = tempServerDir.resolve("delete_test.txt");
        Files.writeString(remoteFile, "File to be deleted");
        
        // ファイルが存在することを確認
        assertTrue(Files.exists(remoteFile));
        
        // ファイルを削除（相対パスを使用）
        assertDoesNotThrow(() -> sftpUtil.deleteFile("/delete_test.txt"));
        
        // ファイルが削除されたことを確認
        assertFalse(Files.exists(remoteFile));
        
        sftpUtil.disconnect();
    }

    @Test
    void testFileExists(@TempDir Path tempTestDir) throws IOException {
        // ファイル存在確認テスト
        sftpUtil.connect();
        
        String remoteFilePath = "/exists_test.txt";
        
        // 最初は存在しない
        assertFalse(sftpUtil.fileExists(remoteFilePath));
        
        // ファイルを作成
        Path remoteFile = tempServerDir.resolve("exists_test.txt");
        Files.writeString(remoteFile, "Test file");
        
        // 存在することを確認
        assertTrue(sftpUtil.fileExists(remoteFilePath));
        
        sftpUtil.disconnect();
    }

    @Test
    void testUploadFile_Exception_NotConnected() {
        // 未接続状態でのアップロード試行
        assertThrows(FileTransferException.class, 
            () -> sftpUtil.uploadFile("/nonexistent/file.txt", "/remote/file.txt"));
    }

    @Test
    void testDownloadFile_Exception_FileNotFound() throws IOException {
        // 存在しないファイルのダウンロード
        sftpUtil.connect();
        
        assertThrows(FileTransferException.class, 
            () -> sftpUtil.downloadFile("/nonexistent.txt", "/tmp/local.txt"));
        
        sftpUtil.disconnect();
    }

    @Test
    void testTryWithResources(@TempDir Path tempTestDir) throws IOException {
        // try-with-resourcesのテスト
        Path remoteFile = tempServerDir.resolve("resource_test.txt");
        Files.writeString(remoteFile, "Test file for try-with-resources");
        
        SftpUtil util = new SftpUtil(TEST_HOST, TEST_PORT, TEST_USERNAME, TEST_PASSWORD, 10000);
        
        try (util) {
            util.connect();
            assertTrue(util.fileExists("/resource_test.txt"));
        }
        
        // リソースが自動的にクローズされることを確認
        assertFalse(util.isConnected());
    }

    @Test
    void testConnect_WithPrivateKey() {
        // 秘密鍵認証のテスト（モックの秘密鍵パスを指定）
        // 注: 実際の秘密鍵ファイルが必要なため、このテストは実際の環境では動作しない可能性がある
        SftpUtil keyUtil = new SftpUtil(TEST_HOST, TEST_PORT, TEST_USERNAME, TEST_PASSWORD, 
                                        "/nonexistent/key", null, 10000);
        
        // パスワード認証にフォールバックするため、接続は成功する
        assertDoesNotThrow(() -> keyUtil.connect());
        assertTrue(keyUtil.isConnected());
        keyUtil.disconnect();
    }

    @Test
    void testListFiles_EmptyDirectory(@TempDir Path tempTestDir) throws IOException {
        // 空のディレクトリのリストテスト
        sftpUtil.connect();
        
        Path emptyDir = tempServerDir.resolve("empty_dir");
        Files.createDirectory(emptyDir);
        
        List<String> files = sftpUtil.listFiles("/empty_dir");
        
        // "." と ".." は除外されるため、空のリストが返される
        assertEquals(0, files.size());
        
        sftpUtil.disconnect();
    }
}
