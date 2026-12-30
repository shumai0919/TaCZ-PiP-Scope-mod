# TaCZ Enhanced PiP Scopes

**0.1.2** · Minecraft 1.20.1 · Forge · クライアント用 · 作者 shumoi

TaCZのスコープを覗くと、レンズの中だけが拡大されます。周囲の視野を保ったまま遠くの対象を狙えるPicture-in-Picture（PiP）方式です。レンズの開口はスコープの形に沿い、銃の動きや視線のずれに応じて縁に影がかかります。

[CurseForge プロジェクト](https://www.curseforge.com/minecraft/mc-mods/tacz-enhanced-pip-scopes) · [配布ファイル一覧](https://www.curseforge.com/minecraft/mc-mods/tacz-enhanced-pip-scopes/files/all) · [変更履歴](CHANGELOG.md) · [GitHub Releases](https://github.com/shumai0919/TaCZ-PiP-Scope-mod/releases)

## 導入・更新

Minecraft 1.20.1、Forge 47.4.10以上、Java 17、Timeless and Classics Zero（TaCZ）1.1.8-hotfix2以上が必要です。ガンパックに追加の依存MODがある場合は、そちらも導入してください。

**TaCZ 1.2.0-hotfix2を使う場合は、PiPを0.1.2以上に更新してください。** TaCZ側の描画処理が変わったため、PiP 0.1.1との組み合わせでは起動時にエラーが発生します。TaCZ 1.1.8-hotfix2でも動作を確認しています。TaCZ Mesh Loaderを併用する場合、TaCZ 1.2.0-hotfix2の検証環境ではMesh Loaderを0.3.0に更新するとワールドを開けました。

0.1.2では、対応スコープを構えたときに銃本体が手前に寄って大きく見える動きを抑えました。構えを解くときもレンズ内の倍率を保ち、銃の動きに合わせて見える範囲が狭くなります。

1. Minecraftを終了し、クライアントの `mods` フォルダーから旧版や検証版のJARを外します。
2. CurseForgeで対象バージョンのJARを選び、同じフォルダーに入れます。GitHubの「Source code」は開発用のソース一式です。
3. 起動後、Mods画面で「TaCZ Enhanced PiP Scopes」とバージョンを確認します。

**0.1.0から更新する場合**、初回起動時に旧設定を新しいカテゴリへ自動移行します。移行前のファイルは `config/tacz_pip_scope-client.toml.before-groups.bak` に保存されます。既に同名のバックアップがある場合は上書きしません。

## レンズの見た目を変える

任意MODのConfiguredを導入するとゲーム内で設定できます。ファイルから編集する場合は `config/tacz_pip_scope-client.toml` を開きます。

「レンズ効果を有効にする」の下にある「レンズ効果のプリセット」で効果の組み合わせを選べます。各効果の強さ、PiP解像度、更新上限は変わりません。

| プリセット | 有効になる効果 |
| --- | --- |
| CUSTOM（初期値） | 個別のオン・オフ設定を使用 |
| LOW | 歪み、周辺減光、コーティング |
| MEDIUM | LOWに外周屈折、色収差、かすみ、傷、汚れを追加 |
| HIGH | MEDIUMに反射光、ゴースト、周辺ぼかしを追加 |

個別のスイッチを反映するには、プリセットを **CUSTOM** に戻してください。傷・汚れには4種類の画像があり、初期値は「拭き跡」です。「傷の本数」は数式方式でのみ使います。画像方式では「傷の濃さ」を調整してください。[傷・汚れの設定一覧](docs/SURFACE_SETTINGS.md)

「銃の映り方・非ADS時の反射」ではレンズ内の銃の表示とぼかしを調整できます。ぼかしの初期値は0.05です。ぼかしが有効で強さが正のときは、倍率とともにぼかしが強くなり、8倍以上でレンズ内の銃が非表示になります。

## FPSを改善する

PiPではスコープ用にワールドを追加描画します。負荷が気になる場合は「パフォーマンス」で、まずPiP描画解像度かPiP最大FPSを下げてください。

| 設定 | 初期値 | 調整の目安 |
| --- | --- | --- |
| PiP描画解像度 | 75% | 下げるほどレンズ内の細部が粗くなります。 |
| PiP最大FPS | 30 | 0で上限なし。下げるとレンズ内の動きが粗くなります。 |
| レンズ周辺に描画範囲を絞る | オン | レンズ位置に合わせて必要な範囲を描画します。見切れがあればオフを試してください。 |
| PiP描画距離の上限 | 0（制限なし） | 1～64チャンクで指定できます。短くすると遠くの対象も消えます。 |

**Distant Horizons（DH）導入時はPiP描画距離の上限を適用しません。** 通常地形とDHの遠景の間に空白が生じるのを防ぎます。保存した上限値は維持され、レンズ周辺に描画範囲を絞る機能も使えます。

エンティティ、影、ブロックエンティティ、パーティクル、マズルフラッシュも個別に切り替えられます。エンティティをオフにすると、レンズ内でプレイヤーやMobも見えなくなります。

## 任意MODとの互換性

| MOD | 互換処理の対象 |
| --- | --- |
| Embeddium | 0.3.20～0.3.25、0.3.27～0.3.31（Minecraft 1.20.1用） |
| Oculus | 1.7.0、1.8.0 |
| Acedium | 0.2.7-beta向けの互換処理 |
| Distant Horizons | 2.2.1-a、内部構造が適合する3.3.0以上の正式版 |

各MODの依存条件も満たす必要があります。例えば、DH 3.3.3とOculusを併用する場合はOculus 1.8.0を使用してください。すべての組み合わせやシェーダーパック、ガンパックでの動作は保証していません。[DHの検証手順と制約](docs/DH_COMPATIBILITY.md)

- グラフィックス設定のFabulousとAcceleratedRenderingは非対応です。
- EOS「ヘレナの釘」など、一部のHUD型照準器は黒画面を防ぐためTaCZ標準の表示とズームを使用します。

## ビルドと検証

Java 17で `./gradlew build`（Windowsでは `.\gradlew.bat build`）を実行します。成果物は `build/libs/tacz-enhanced-pip-scopes-0.1.2.jar`、MOD IDは `tacz_pip_scope` です。Gradleのビルドと実ゲームでの確認は別に行います。

[導入後の確認手順](TESTING.md) · [開発資料・素材の生成記録](docs/INDEX.md)

ライセンスはAll Rights Reservedです。
