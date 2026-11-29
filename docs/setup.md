# セットアップと起動手順

このドキュメントは、GitHubから取得したリポジトリの状態だけで、ローカルのH2データベースを使うSpring Bootアプリを起動する手順です。

## 必要な環境

- Git
- Java 25
- インターネット接続（初回のGradle依存関係取得時）

このリポジトリにはGradle Wrapperが含まれているため、別途Gradleをインストールする必要はありません。

## リポジトリの取得

WindowsでGit Bashまたはコマンドプロンプトを開きます。

```bash
git clone https://github.com/e1b24064/isdev-t3.git
cd isdev-t3
```

Git Bashで次のコマンドを実行します。

```bash
java -version
./gradlew --version
```

Java 25とGradle Wrapperが認識されていることを確認します。表示されない場合は、JDK 25を導入して`JAVA_HOME`と`PATH`を設定します。

## データベースの準備

アプリケーションは組み込みH2データベースを利用します。起動時に`src/main/resources/schema.sql`でテーブルを作成し、`src/main/resources/data.sql`で利用者と問題を初期登録します。

特別なデータベースサーバーのインストールや接続設定は不要です。

初期利用者は次のとおりです。

| ロール | ユーザー名 | パスワード |
| --- | --- | --- |
| 管理者 | `admin` | `p@ss` |
| 参加者 | `participant` | `p@ss` |
| 参加者 | `participant2` | `p@ss` |
| 参加者 | `participant3` | `p@ss` |
| 参加者 | `participant4` | `p@ss` |

## アプリケーションの起動

リポジトリのルートで次を実行します。

```bash
./gradlew bootRun
```

起動完了後、ブラウザで次へアクセスします。

```text
http://localhost:8080/login
```

ログイン画面が表示され、初期利用者でログインできれば準備完了です。

起動を停止する場合は、起動中のターミナルで`Ctrl+C`を押します。

## テストの実行

リポジトリのルートで次を実行します。

```bash
./gradlew test
```

テストが完了した後、失敗したテストがないことを確認します。
