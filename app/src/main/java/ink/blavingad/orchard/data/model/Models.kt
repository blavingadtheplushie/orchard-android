package ink.blavingad.orchard.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Me(
    val id: String,
    val email: String,
    val username: String,
    val firstName: String? = null,
    val lastName: String? = null,
    val imageUrl: String? = null,
    val homeOrganizationId: String? = null,
    val sessionOrganizationId: String? = null,
)

@Serializable
data class Organization(
    val id: String,
    val name: String,
    val slug: String,
)

@Serializable
data class Ingress(
    val id: String,
    val host: String,
    val path: String? = null,
    val tlsEnabled: Boolean = false,
    val url: String? = null,
)

@Serializable
data class DeploymentSummary(
    val id: String,
    val name: String,
    val displayName: String? = null,
    val status: String,
    val ingresses: List<Ingress> = emptyList(),
)

@Serializable
data class Project(
    val id: String,
    val organizationId: String,
    val name: String,
    val slug: String,
    val description: String? = null,
    val repositoryUrl: String? = null,
    val icon: String? = null,
    val namespace: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val organization: Organization? = null,
    val owner: Owner? = null,
    val deployments: List<DeploymentSummary> = emptyList(),
    @SerialName("_count") val count: Count? = null,
    val canEdit: Boolean = false,
) {
    @Serializable
    data class Owner(val username: String? = null)

    @Serializable
    data class Count(
        val deployments: Int = 0,
        val databases: Int = 0,
        val ingresses: Int = 0,
    )
}

@Serializable
data class ProjectRef(
    val id: String,
    val name: String,
    val slug: String,
    val organizationId: String,
)

@Serializable
data class Deployment(
    val id: String,
    val name: String,
    val displayName: String? = null,
    val icon: String? = null,
    val status: String,
    val buildStatus: String? = null,
    val image: String? = null,
    val githubRepo: String? = null,
    val githubBranch: String? = null,
    val updatedAt: String? = null,
    val replicas: Int = 1,
    val stopped: Boolean = false,
    val project: ProjectRef? = null,
    val ingresses: List<Ingress> = emptyList(),
)

@Serializable
data class BuildRun(
    val id: String,
    val status: String,
    val triggerType: String? = null,
    val commitSha: String? = null,
    val commitMessage: String? = null,
    val commitAuthorUsername: String? = null,
    val branch: String? = null,
    val detail: String? = null,
    val scheduledAt: String? = null,
    val startedAt: String? = null,
    val finishedAt: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class EnvVar(
    val key: String,
    val value: String? = null,
    val secret: Boolean = false,
)

@Serializable
data class EnvResponse(
    val env: List<EnvVar> = emptyList(),
)

@Serializable
data class ImageHistoryEntry(
    val id: String? = null,
    val image: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class RecentBuildDeployment(
    val id: String,
    val name: String,
    val displayName: String? = null,
    val image: String? = null,
    val buildStatus: String? = null,
    val ingresses: List<Ingress> = emptyList(),
    val project: RecentBuildProject? = null,
) {
    @Serializable
    data class RecentBuildProject(val name: String? = null)
}

@Serializable
data class RecentBuild(
    val id: String,
    val commitSha: String? = null,
    val commitMessage: String? = null,
    val branch: String? = null,
    val triggerType: String? = null,
    val isActive: Boolean = false,
    val buildStartedAt: String? = null,
    val buildCompletedAt: String? = null,
    val createdAt: String? = null,
    val deployment: RecentBuildDeployment? = null,
)

@Serializable
data class RecentBuildsResponse(
    val active: List<RecentBuild> = emptyList(),
    val recent: List<RecentBuild> = emptyList(),
)

@Serializable
data class LogEntry(
    val timestamp: String? = null,
    val level: String? = null,
    val message: String? = null,
    val raw: String? = null,
    val metadata: LogMetadata? = null,
) {
    @Serializable
    data class LogMetadata(val pod: String? = null)
}

@Serializable
data class LogsContext(
    val source: String? = null,
    val entries: List<LogEntry> = emptyList(),
)

@Serializable
data class CreateProjectRequest(
    val name: String,
    val description: String? = null,
)

@Serializable
data class CreateDeploymentRequest(
    val name: String,
    val image: String,
    val port: Int? = null,
    val replicas: Int? = null,
    val env: List<EnvVar> = emptyList(),
)

@Serializable
data class CreateFromGithubRequest(
    val name: String,
    val repoUrl: String? = null,
    val githubRepo: String? = null,
    val branch: String? = null,
    val buildType: String? = null,
    val dockerfilePath: String? = null,
    val framework: String? = null,
    val installCommand: String? = null,
    val buildCommand: String? = null,
    val outputDirectory: String? = null,
    val port: Int? = null,
    val replicas: Int? = null,
    val env: List<EnvVar> = emptyList(),
)

@Serializable
data class ScaleRequest(val replicas: Int)

@Serializable
data class SetEnvRequest(val env: List<EnvVar>)

@Serializable
data class UpdateResourcesRequest(
    val cpuRequestMilli: Int? = null,
    val memoryRequestBytes: Long? = null,
)

@Serializable
data class UpdateImageRequest(val image: String)

@Serializable
data class RollbackRequest(val imageHistoryId: String? = null)

@Serializable
data class AutoDeployRequest(
    val branch: String,
    val paths: List<String> = emptyList(),
)

@Serializable
data class AutoDeploy(
    val enabled: Boolean = false,
    val branch: String? = null,
    val paths: List<String> = emptyList(),
)
