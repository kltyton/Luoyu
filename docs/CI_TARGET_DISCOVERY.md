# CI

根 `writeCiMatrix` 读取目标 `gradle.properties`，输出启用目标的 Windows/Linux 矩阵及 `has_targets` 标记。不额外维护 `ci.properties`，不调用 Python 或 PowerShell 发现脚本。

传入 `TEMPLE_CHANGED_FILES`（或 `-PtempleChangedFiles`）时，若全部变更都位于具体 `targets/<id>/` 子目录下，则仅输出受影响的启用目标；只要变更涉及 `common/`、`gradle/`、`buildSrc/` 或根目录等共享路径，或手动触发 `workflow_dispatch`，均回退到全量启用目标。所有命中目标均被禁用或已删除时，`has_targets=false`，`build` 作业自动跳过，汇总作业 `verify` 校验发现与跳过状态。

CI 只运行原生目标 `build_<id>` 与 `verify_<id>`，安装所需 JDK，并检查实际 JAR。没有空 common test job、默认 clean 或盲目重试；没有客户端或模组平台上传。

工作流使用 checkout v7、setup-java v5、setup-gradle v6 和 upload-artifact v7。矩阵继续来自目标配置，同一目标分别使用 Windows/Linux 托管 runner，编译 Java 与 Gradle Java 按目标声明安装。

```mermaid
flowchart LR
    P["targets/*/gradle.properties"] --> D["writeCiMatrix"]
    D --> W["Windows runner"]
    D --> L["Linux runner"]
    W --> B["build_&lt;target&gt; + verify_&lt;target&gt;"]
    L --> B
    B --> A["上传该目标的 build/libs/*.jar"]
```

本地输出与 CI 结论分别绑定实际目标和场景。未实际运行 Actions 时只报告工作流已配置。
