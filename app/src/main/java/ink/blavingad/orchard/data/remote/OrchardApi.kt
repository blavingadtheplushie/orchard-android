package ink.blavingad.orchard.data.remote

import ink.blavingad.orchard.data.model.AutoDeploy
import ink.blavingad.orchard.data.model.AutoDeployRequest
import ink.blavingad.orchard.data.model.BuildRun
import ink.blavingad.orchard.data.model.CreateDeploymentRequest
import ink.blavingad.orchard.data.model.CreateFromGithubRequest
import ink.blavingad.orchard.data.model.CreateProjectRequest
import ink.blavingad.orchard.data.model.Deployment
import ink.blavingad.orchard.data.model.EnvResponse
import ink.blavingad.orchard.data.model.ImageHistoryEntry
import ink.blavingad.orchard.data.model.LogsContext
import ink.blavingad.orchard.data.model.Me
import ink.blavingad.orchard.data.model.Project
import ink.blavingad.orchard.data.model.RecentBuildsResponse
import ink.blavingad.orchard.data.model.RollbackRequest
import ink.blavingad.orchard.data.model.ScaleRequest
import ink.blavingad.orchard.data.model.SetEnvRequest
import ink.blavingad.orchard.data.model.UpdateImageRequest
import ink.blavingad.orchard.data.model.UpdateResourcesRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface OrchardApi {

    @GET("auth/me")
    suspend fun me(): Me

    // ---- projects ----

    @GET("projects")
    suspend fun projects(): List<Project>

    @GET("projects/{id}")
    suspend fun project(@Path("id") id: String): Project

    @POST("projects")
    suspend fun createProject(@Body body: CreateProjectRequest): Project

    @DELETE("projects/{id}")
    suspend fun deleteProject(@Path("id") id: String): Response<Unit>

    // ---- deployments ----

    @GET("deployments")
    suspend fun deployments(@Query("orgId") orgId: String? = null): List<Deployment>

    @GET("deployments/{id}")
    suspend fun deployment(@Path("id") id: String): Deployment

    @GET("projects/{id}/deployments")
    suspend fun projectDeployments(@Path("id") projectId: String): List<Deployment>

    @POST("projects/{id}/deployments")
    suspend fun createDeployment(@Path("id") projectId: String, @Body body: CreateDeploymentRequest): Deployment

    @POST("projects/{id}/deployments/from-github")
    suspend fun createDeploymentFromGithub(@Path("id") projectId: String, @Body body: CreateFromGithubRequest): Deployment

    @DELETE("deployments/{id}")
    suspend fun deleteDeployment(@Path("id") id: String): Response<Unit>

    @POST("deployments/{id}/restart")
    suspend fun restart(@Path("id") id: String): Response<Unit>

    @POST("deployments/{id}/rebuild")
    suspend fun rebuild(@Path("id") id: String): Response<Unit>

    @POST("deployments/{id}/rollback")
    suspend fun rollback(@Path("id") id: String, @Body body: RollbackRequest = RollbackRequest()): Response<Unit>

    @POST("deployments/{id}/rollback/{imageHistoryId}")
    suspend fun rollbackTo(@Path("id") id: String, @Path("imageHistoryId") imageHistoryId: String): Response<Unit>

    @POST("deployments/{id}/scale")
    suspend fun scale(@Path("id") id: String, @Body body: ScaleRequest): Response<Unit>

    @PATCH("deployments/{id}/image")
    suspend fun updateImage(@Path("id") id: String, @Body body: UpdateImageRequest): Deployment

    // ---- env, resources, auto-deploy ----

    @GET("deployments/{id}/env")
    suspend fun env(@Path("id") id: String): EnvResponse

    @PUT("deployments/{id}/env")
    suspend fun setEnv(@Path("id") id: String, @Body body: SetEnvRequest): Response<Unit>

    @PATCH("deployments/{id}/resources")
    suspend fun setResources(@Path("id") id: String, @Body body: UpdateResourcesRequest): Response<Unit>

    @GET("deployments/{id}/auto-deploy")
    suspend fun autoDeploy(@Path("id") id: String): AutoDeploy

    @POST("deployments/{id}/auto-deploy/enable")
    suspend fun enableAutoDeploy(@Path("id") id: String, @Body body: AutoDeployRequest): Response<Unit>

    @POST("deployments/{id}/auto-deploy/disable")
    suspend fun disableAutoDeploy(@Path("id") id: String): Response<Unit>

    // ---- builds & history ----

    @GET("deployments/{id}/build-runs")
    suspend fun buildRuns(@Path("id") id: String): List<BuildRun>

    @GET("deployments/{id}/build-runs/{runId}/logs")
    suspend fun buildRunLogs(@Path("id") id: String, @Path("runId") runId: String): Map<String, String>

    @GET("deployments/{id}/image-history")
    suspend fun imageHistory(@Path("id") id: String): List<ImageHistoryEntry>

    @GET("deployments/recent-builds")
    suspend fun recentBuilds(): RecentBuildsResponse

    // ---- logs ----

    @GET("deployments/{id}/logs")
    suspend fun logs(@Path("id") id: String): Map<String, String>

    @GET("observe/deployments/{id}/logs/context")
    suspend fun logsContext(
        @Path("id") id: String,
        @Query("at") at: String? = null,
        @Query("before") before: Int? = null,
        @Query("after") after: Int? = null,
    ): LogsContext
}
