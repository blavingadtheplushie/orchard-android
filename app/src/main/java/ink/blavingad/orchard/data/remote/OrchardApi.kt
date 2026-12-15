package ink.blavingad.orchard.data.remote

import ink.blavingad.orchard.data.model.AutoDeploy
import ink.blavingad.orchard.data.model.AutoDeployRequest
import ink.blavingad.orchard.data.model.BackupRequest
import ink.blavingad.orchard.data.model.BuildLogResponse
import ink.blavingad.orchard.data.model.BuildRun
import ink.blavingad.orchard.data.model.BuildRunLogs
import ink.blavingad.orchard.data.model.CreateDatabaseRequest
import ink.blavingad.orchard.data.model.CreateDeploymentRequest
import ink.blavingad.orchard.data.model.CreateFromGithubRequest
import ink.blavingad.orchard.data.model.CreateProjectRequest
import ink.blavingad.orchard.data.model.DeployTemplateRequest
import ink.blavingad.orchard.data.model.TemplateDetail
import ink.blavingad.orchard.data.model.Database
import ink.blavingad.orchard.data.model.DatabaseBackup
import ink.blavingad.orchard.data.model.DatabaseConnection
import ink.blavingad.orchard.data.model.Deployment
import ink.blavingad.orchard.data.model.DeploymentStats
import ink.blavingad.orchard.data.model.EmptyBody
import ink.blavingad.orchard.data.model.GithubBranch
import ink.blavingad.orchard.data.model.GithubReposResponse
import ink.blavingad.orchard.data.model.GithubStatus
import ink.blavingad.orchard.data.model.Me
import ink.blavingad.orchard.data.model.PodFileContent
import ink.blavingad.orchard.data.model.PodFileListing
import ink.blavingad.orchard.data.model.PodFileWrite
import ink.blavingad.orchard.data.model.Pod
import ink.blavingad.orchard.data.model.MetricsResponse
import ink.blavingad.orchard.data.model.Overview
import ink.blavingad.orchard.data.model.Project
import ink.blavingad.orchard.data.model.RecentBuildsResponse
import ink.blavingad.orchard.data.model.RenameRequest
import ink.blavingad.orchard.data.model.ScaleRequest
import ink.blavingad.orchard.data.model.SetEnvRequest
import ink.blavingad.orchard.data.model.StructuredLogs
import ink.blavingad.orchard.data.model.TemplateInstance
import ink.blavingad.orchard.data.model.TemplateSummary
import ink.blavingad.orchard.data.model.UpdateImageRequest
import ink.blavingad.orchard.data.model.UpdateProjectRequest
import ink.blavingad.orchard.data.model.UpdateResourcesRequest
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

/**
 * Orchard's REST API (`/apiv1`). Every route and body here was checked
 * against the server's controllers; mutation responses are read as raw
 * JSON because the app re-fetches the resource afterwards anyway.
 */
interface OrchardApi {

    @GET("auth/me")
    suspend fun me(): Me

    @GET("overview")
    suspend fun overview(): Overview

    // ---- projects ----

    @GET("projects/{id}")
    suspend fun project(@Path("id") id: String): Project

    @POST("projects")
    suspend fun createProject(@Body body: CreateProjectRequest): Project

    @PATCH("projects/{id}")
    suspend fun updateProject(@Path("id") id: String, @Body body: UpdateProjectRequest): Response<ResponseBody>

    @DELETE("projects/{id}")
    suspend fun deleteProject(@Path("id") id: String): Response<ResponseBody>

    // ---- deployments ----

    @GET("deployments/{id}")
    suspend fun deployment(@Path("id") id: String): Deployment

    @POST("projects/{id}/deployments")
    suspend fun createDeployment(@Path("id") projectId: String, @Body body: CreateDeploymentRequest): Deployment

    @POST("projects/{id}/deployments/from-github")
    suspend fun createDeploymentFromGithub(@Path("id") projectId: String, @Body body: CreateFromGithubRequest): Deployment

    @DELETE("deployments/{id}")
    suspend fun deleteDeployment(@Path("id") id: String): Response<ResponseBody>

    @GET("deployments/{id}/pods")
    suspend fun deploymentPods(@Path("id") id: String): List<Pod>

    @POST("deployments/{id}/restart")
    suspend fun restart(@Path("id") id: String, @Body body: EmptyBody = EmptyBody()): Response<ResponseBody>

    @POST("deployments/{id}/rebuild")
    suspend fun rebuild(@Path("id") id: String, @Body body: EmptyBody = EmptyBody()): Response<ResponseBody>

    @POST("deployments/{id}/cancel")
    suspend fun cancelBuild(@Path("id") id: String, @Body body: EmptyBody = EmptyBody()): Response<ResponseBody>

    @POST("deployments/{id}/stop")
    suspend fun stop(@Path("id") id: String, @Body body: EmptyBody = EmptyBody()): Response<ResponseBody>

    @POST("deployments/{id}/start")
    suspend fun start(@Path("id") id: String, @Body body: EmptyBody = EmptyBody()): Response<ResponseBody>

    @POST("deployments/{id}/rollback")
    suspend fun rollback(@Path("id") id: String, @Body body: EmptyBody = EmptyBody()): Response<ResponseBody>

    @POST("deployments/{id}/rollback/{imageHistoryId}")
    suspend fun rollbackTo(
        @Path("id") id: String,
        @Path("imageHistoryId") imageHistoryId: String,
        @Body body: EmptyBody = EmptyBody(),
    ): Response<ResponseBody>

    @POST("deployments/{id}/scale")
    suspend fun scale(@Path("id") id: String, @Body body: ScaleRequest): Response<ResponseBody>

    @PATCH("deployments/{id}/name")
    suspend fun rename(@Path("id") id: String, @Body body: RenameRequest): Response<ResponseBody>

    @PATCH("deployments/{id}/image")
    suspend fun updateImage(@Path("id") id: String, @Body body: UpdateImageRequest): Response<ResponseBody>

    @PUT("deployments/{id}/env")
    suspend fun setEnv(@Path("id") id: String, @Body body: SetEnvRequest): Response<ResponseBody>

    @PATCH("deployments/{id}/resources")
    suspend fun setResources(@Path("id") id: String, @Body body: UpdateResourcesRequest): Response<ResponseBody>

    @GET("deployments/{id}/auto-deploy")
    suspend fun autoDeploy(@Path("id") id: String): AutoDeploy

    @POST("deployments/{id}/auto-deploy/enable")
    suspend fun enableAutoDeploy(@Path("id") id: String, @Body body: AutoDeployRequest): Response<ResponseBody>

    @POST("deployments/{id}/auto-deploy/disable")
    suspend fun disableAutoDeploy(@Path("id") id: String, @Body body: EmptyBody = EmptyBody()): Response<ResponseBody>

    // ---- builds ----

    @GET("deployments/{id}/build-runs")
    suspend fun buildRuns(@Path("id") id: String, @Query("limit") limit: Int = 30): List<BuildRun>

    @GET("deployments/{id}/build-runs/{runId}/logs")
    suspend fun buildRunLogs(@Path("id") id: String, @Path("runId") runId: String): BuildRunLogs

    @GET("deployments/{id}/logs")
    suspend fun currentBuildLogs(@Path("id") id: String): BuildLogResponse

    @GET("deployments/recent-builds")
    suspend fun recentBuilds(): RecentBuildsResponse

    // ---- observability ----

    @GET("observe/deployments/{id}/overview")
    suspend fun stats(@Path("id") id: String): DeploymentStats

    @GET("deployments/{id}/metrics")
    suspend fun metrics(
        @Path("id") id: String,
        @Query("start") start: Long,
        @Query("end") end: Long,
        @Query("step") step: Long,
    ): MetricsResponse

    @GET("observe/deployments/{id}/logs/structured")
    suspend fun structuredLogs(
        @Path("id") id: String,
        @Query("tailLines") tailLines: Int = 300,
    ): StructuredLogs

    // ---- databases ----

    @GET("databases/{id}")
    suspend fun database(@Path("id") id: String, @Query("fast") fast: String? = null): Database

    @POST("projects/{id}/databases")
    suspend fun createDatabase(@Path("id") projectId: String, @Body body: CreateDatabaseRequest): Database

    @GET("databases/{id}/connection")
    suspend fun databaseConnection(@Path("id") id: String): DatabaseConnection

    @GET("databases/{id}/backups")
    suspend fun databaseBackups(@Path("id") id: String): List<DatabaseBackup>

    @POST("databases/{id}/backups")
    suspend fun createBackup(@Path("id") id: String, @Body body: BackupRequest = BackupRequest()): Response<ResponseBody>

    @POST("databases/{id}/stop")
    suspend fun stopDatabase(@Path("id") id: String, @Body body: EmptyBody = EmptyBody()): Response<ResponseBody>

    @POST("databases/{id}/start")
    suspend fun startDatabase(@Path("id") id: String, @Body body: EmptyBody = EmptyBody()): Response<ResponseBody>

    @POST("databases/{id}/restart")
    suspend fun restartDatabase(@Path("id") id: String, @Body body: EmptyBody = EmptyBody()): Response<ResponseBody>

    @DELETE("databases/{id}")
    suspend fun deleteDatabase(@Path("id") id: String): Response<ResponseBody>

    // ---- templates ----

    @GET("templates")
    suspend fun templates(): List<TemplateSummary>

    @GET("templates/{id}")
    suspend fun template(@Path("id") id: String): TemplateDetail

    @POST("projects/{id}/template-instances")
    suspend fun deployTemplate(@Path("id") projectId: String, @Body body: DeployTemplateRequest): TemplateInstance

    @GET("projects/{id}/template-instances")
    suspend fun templateInstances(@Path("id") projectId: String): List<TemplateInstance>

    @GET("template-instances/{id}")
    suspend fun templateInstance(@Path("id") id: String): TemplateInstance

    @PATCH("template-instances/{id}/name")
    suspend fun renameTemplateInstance(@Path("id") id: String, @Body body: RenameRequest): TemplateInstance

    @DELETE("template-instances/{id}")
    suspend fun deleteTemplateInstance(@Path("id") id: String): Response<ResponseBody>

    // ---- pod files (requires the exec token scope) ----

    @GET("pods/{pod}/files")
    suspend fun listFiles(
        @Path("pod") pod: String,
        @Query("namespace") namespace: String,
        @Query("path") path: String,
        @Query("container") container: String? = null,
    ): PodFileListing

    @GET("pods/{pod}/files/content")
    suspend fun readFile(
        @Path("pod") pod: String,
        @Query("namespace") namespace: String,
        @Query("path") path: String,
        @Query("container") container: String? = null,
    ): PodFileContent

    @PUT("pods/{pod}/files/content")
    suspend fun writeFile(
        @Path("pod") pod: String,
        @Query("namespace") namespace: String,
        @Query("path") path: String,
        @Query("container") container: String? = null,
        @Body body: PodFileWrite,
    ): Response<ResponseBody>

    @PUT("pods/{pod}/files/upload")
    suspend fun uploadFile(
        @Path("pod") pod: String,
        @Query("namespace") namespace: String,
        @Query("path") path: String,
        @Query("overwrite") overwrite: Boolean,
        @Query("container") container: String? = null,
        @Body body: RequestBody,
    ): Response<ResponseBody>

    @Streaming
    @GET("pods/{pod}/files/download")
    suspend fun downloadFile(
        @Path("pod") pod: String,
        @Query("namespace") namespace: String,
        @Query("path") path: String,
        @Query("container") container: String? = null,
    ): Response<ResponseBody>

    @POST("pods/{pod}/files/mkdir")
    suspend fun makeFolder(
        @Path("pod") pod: String,
        @Query("namespace") namespace: String,
        @Query("path") path: String,
        @Query("container") container: String? = null,
    ): Response<ResponseBody>

    @POST("pods/{pod}/files/move")
    suspend fun moveFile(
        @Path("pod") pod: String,
        @Query("namespace") namespace: String,
        @Query("path") path: String,
        @Query("to") to: String,
        @Query("container") container: String? = null,
    ): Response<ResponseBody>

    @DELETE("pods/{pod}/files")
    suspend fun deleteFile(
        @Path("pod") pod: String,
        @Query("namespace") namespace: String,
        @Query("path") path: String,
        @Query("container") container: String? = null,
    ): Response<ResponseBody>

    // ---- github ----

    @GET("github/status")
    suspend fun githubStatus(): GithubStatus

    @GET("github/repositories")
    suspend fun githubRepos(): GithubReposResponse

    @GET("github/repositories/{owner}/{repo}/branches")
    suspend fun githubBranches(@Path("owner") owner: String, @Path("repo") repo: String): List<GithubBranch>
}
