package com.example.examplespringbootsftp.util;

import org.apache.commons.net.ftp.FTPFile;
import org.apache.commons.net.ftp.FTPSClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * FtpsUtilのテストクラス（Mockitoを使用）
 */
class FtpsUtilTest {

    private static final String TEST_HOST = "localhost";
    private static final int TEST_PORT = 21;
    private static final String TEST_USERNAME = "testuser";
    private static final String TEST_PASSWORD = "testpass";
    
    private FtpsUtil ftpsUtil;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        ftpsUtil = new FtpsUtil(TEST_HOST, TEST_PORT, TEST_USERNAME, TEST_PASSWORD, 10000, true);
    }

    @Test
    void testConstructor() {
        // コンストラクタのテスト
        assertNotNull(ftpsUtil);
        assertFalse(ftpsUtil.isConnected());
    }

    @Test
    void testConnect_Exception_WrongCredentials() {
        // 接続失敗のテスト（実際のサーバーがない場合）
        assertThrows(FileTransferException.class, () -> ftpsUtil.connect());
    }

    @Test
    void testIsConnected_InitiallyFalse() {
        // 初期状態では未接続
        assertFalse(ftpsUtil.isConnected());
    }

    @Test
    void testDisconnect_WhenNotConnected() {
        // 未接続の状態で切断を呼び出してもエラーにならない
        assertDoesNotThrow(() -> ftpsUtil.disconnect());
    }

    @Test
    void testUploadFile_NotConnected(@TempDir Path tempDir) throws IOException {
        // 未接続状態でのアップロード試行
        Path localFile = tempDir.resolve("test.txt");
        Files.writeString(localFile, "test content");
        
        assertThrows(FileTransferException.class, 
            () -> ftpsUtil.uploadFile(localFile.toString(), "/remote/test.txt"));
    }

    @Test
    void testDownloadFile_NotConnected(@TempDir Path tempDir) throws IOException {
        // 未接続状態でのダウンロード試行
        Path localFile = tempDir.resolve("test.txt");
        
        assertThrows(FileTransferException.class, 
            () -> ftpsUtil.downloadFile("/remote/test.txt", localFile.toString()));
    }

    @Test
    void testListFiles_NotConnected() {
        // 未接続状態でのファイル一覧取得試行
        assertThrows(FileTransferException.class, 
            () -> ftpsUtil.listFiles("/"));
    }

    @Test
    void testDeleteFile_NotConnected() {
        // 未接続状態でのファイル削除試行
        assertThrows(FileTransferException.class, 
            () -> ftpsUtil.deleteFile("/remote/test.txt"));
    }

    @Test
    void testFileExists_NotConnected() {
        // 未接続状態でのファイル存在確認試行
        assertThrows(FileTransferException.class, 
            () -> ftpsUtil.fileExists("/remote/test.txt"));
    }

    @Test
    void testTryWithResources() {
        // try-with-resourcesのテスト
        assertDoesNotThrow(() -> {
            try (FtpsUtil util = new FtpsUtil(TEST_HOST, TEST_PORT, TEST_USERNAME, TEST_PASSWORD, 10000, true)) {
                // リソースは自動的にクローズされる
            }
        });
    }

    @Test
    void testClose() {
        // closeメソッドのテスト
        assertDoesNotThrow(() -> ftpsUtil.close());
    }
}
