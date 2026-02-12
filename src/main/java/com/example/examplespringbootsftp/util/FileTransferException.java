package com.example.examplespringbootsftp.util;

/**
 * カスタム例外クラス：ファイル転送操作の失敗を表す
 */
public class FileTransferException extends RuntimeException {
    
    public FileTransferException(String message) {
        super(message);
    }
    
    public FileTransferException(String message, Throwable cause) {
        super(message, cause);
    }
}
