//! Sign-in with Kestrel's own Microsoft app registration.
//!
//! The standard Microsoft identity platform flow for desktop apps: the user signs in on
//! Microsoft's page, the launcher swaps the code for tokens (with PKCE, no client secret), then
//! trades them for Xbox Live and finally Minecraft tokens. `login_with_xbox` only accepts apps
//! that Mojang has approved, so [`CLIENT_ID`] must be the approved one.
//!
//! Until [`CLIENT_ID`] is filled in, the launcher keeps using the sign-in it inherited. Accounts
//! signed in that way keep working afterwards too: refreshing falls back to the old way when
//! Microsoft does not recognise a refresh token as one of ours.
//!
//! This is a child module of `minecraft_auth`, so it shares that module's request helpers.

use super::{
    INSECURE_REQWEST_CLIENT, MINECRAFT_SERVICES_USER_AGENT, MinecraftAuthStep,
    MinecraftAuthenticationError, MinecraftToken, OAuthToken, RequestWithDate,
    auth_retry, get_date_header,
};
use reqwest::StatusCode;
use serde::de::DeserializeOwned;
use serde_json::json;

/// The "Application (client) ID" of Kestrel's app registration in Microsoft Entra.
/// Empty means "not set up yet": the inherited sign-in is used instead.
pub const CLIENT_ID: &str = "1b86546f-aa3e-447b-97dd-8c3abf214fb0";

/// Where Microsoft sends the browser after sign-in, as registered for the app in Entra. The
/// sign-in window watches for this address and closes before anything there matters; the code
/// it carries is useless without this launcher's PKCE verifier anyway.
pub const REDIRECT_URI: &str = "http://localhost";

/// `consumers`: Minecraft accounts are personal Microsoft accounts.
const AUTHORIZE_URL: &str =
    "https://login.microsoftonline.com/consumers/oauth2/v2.0/authorize";
const TOKEN_URL: &str =
    "https://login.microsoftonline.com/consumers/oauth2/v2.0/token";
const SCOPE: &str = "XboxLive.signin offline_access";

/// Set when Mojang turns the app down (not on its allow list), so the rest of this run uses
/// the inherited sign-in instead of failing every time.
static REJECTED: std::sync::atomic::AtomicBool =
    std::sync::atomic::AtomicBool::new(false);

pub fn enabled() -> bool {
    !CLIENT_ID.is_empty()
        && !REJECTED.load(std::sync::atomic::Ordering::Relaxed)
}

/// Whether Mojang turned the app down during this run.
pub fn rejected() -> bool {
    REJECTED.load(std::sync::atomic::Ordering::Relaxed)
}

pub(super) fn mark_rejected() {
    if !REJECTED.swap(true, std::sync::atomic::Ordering::Relaxed) {
        tracing::warn!(
            "Mojang rejected Kestrel's Microsoft app ({CLIENT_ID}); using the inherited sign-in"
        );
    }
}

/// Whether the sign-in window has arrived back at our redirect address.
pub fn is_redirect(url: &str) -> bool {
    // Exactly http://localhost (any path), not e.g. http://localhost.example.com.
    url::Url::parse(url).is_ok_and(|url| {
        url.scheme() == "http"
            && url.host_str() == Some("localhost")
            && url.port().is_none()
    })
}

/// The Microsoft sign-in page to open.
pub fn authorize_url(challenge: &str, state: &str) -> String {
    let mut url = url::Url::parse(AUTHORIZE_URL).expect("valid constant URL");
    url.query_pairs_mut()
        .append_pair("client_id", CLIENT_ID)
        .append_pair("response_type", "code")
        .append_pair("redirect_uri", REDIRECT_URI)
        .append_pair("response_mode", "query")
        .append_pair("scope", SCOPE)
        .append_pair("code_challenge", challenge)
        .append_pair("code_challenge_method", "S256")
        .append_pair("state", state)
        .append_pair("prompt", "select_account");
    url.into()
}

/// Swaps the code from the sign-in page for Microsoft tokens.
pub(super) async fn exchange_code(
    code: &str,
    verifier: &str,
) -> Result<RequestWithDate<OAuthToken>, MinecraftAuthenticationError> {
    token_request(
        &[
            ("client_id", CLIENT_ID),
            ("code", code),
            ("code_verifier", verifier),
            ("grant_type", "authorization_code"),
            ("redirect_uri", REDIRECT_URI),
            ("scope", SCOPE),
        ],
        MinecraftAuthStep::GetOAuthToken,
    )
    .await
}

/// Gets fresh Microsoft tokens with a refresh token from [`exchange_code`].
pub(super) async fn refresh(
    refresh_token: &str,
) -> Result<RequestWithDate<OAuthToken>, MinecraftAuthenticationError> {
    token_request(
        &[
            ("client_id", CLIENT_ID),
            ("refresh_token", refresh_token),
            ("grant_type", "refresh_token"),
            ("redirect_uri", REDIRECT_URI),
            ("scope", SCOPE),
        ],
        MinecraftAuthStep::RefreshOAuthToken,
    )
    .await
}

/// Whether a refresh failed because the token was not issued to Kestrel's app (an account
/// signed in before Kestrel had its own), so the inherited refresh should be tried instead.
pub fn is_foreign_token(error: &MinecraftAuthenticationError) -> bool {
    matches!(
        error,
        MinecraftAuthenticationError::DeserializeResponse {
            step: MinecraftAuthStep::RefreshOAuthToken,
            status_code,
            raw,
            ..
        } if status_code.is_client_error()
            && (raw.contains("invalid_grant")
                || raw.contains("unauthorized_client")
                || raw.contains("invalid_client"))
    )
}

/// Microsoft access token → Xbox Live user token → XSTS token → Minecraft token.
pub(super) async fn minecraft_token(
    access_token: &str,
) -> Result<MinecraftToken, MinecraftAuthenticationError> {
    let user: XboxToken = post_json(
        "https://user.auth.xboxlive.com/user/authenticate",
        json!({
            "Properties": {
                "AuthMethod": "RPS",
                "SiteName": "user.auth.xboxlive.com",
                // "d=" marks a token from the Microsoft identity platform (an Entra app).
                "RpsTicket": format!("d={access_token}"),
            },
            "RelyingParty": "http://auth.xboxlive.com",
            "TokenType": "JWT",
        }),
        MinecraftAuthStep::SisuAuthorize,
    )
    .await?;

    let xsts: XboxToken = post_json(
        "https://xsts.auth.xboxlive.com/xsts/authorize",
        json!({
            "Properties": {
                "SandboxId": "RETAIL",
                "UserTokens": [user.token],
            },
            "RelyingParty": "rp://api.minecraftservices.com/",
            "TokenType": "JWT",
        }),
        MinecraftAuthStep::XstsAuthorize,
    )
    .await?;

    let uhs = xsts
        .display_claims
        .xui
        .first()
        .map(|claim| claim.uhs.clone())
        .ok_or(MinecraftAuthenticationError::NoUserHash)?;

    post_json(
        "https://api.minecraftservices.com/authentication/login_with_xbox",
        json!({ "identityToken": format!("XBL3.0 x={uhs};{}", xsts.token) }),
        MinecraftAuthStep::MinecraftToken,
    )
    .await
}

/// Whether Mojang turned the app down because it is not on their allow list yet.
pub fn is_unapproved_app(error: &MinecraftAuthenticationError) -> bool {
    matches!(
        error,
        MinecraftAuthenticationError::DeserializeResponse {
            step: MinecraftAuthStep::MinecraftToken,
            status_code: StatusCode::FORBIDDEN,
            raw,
            ..
        } if raw.contains("Invalid app registration")
    )
}

#[derive(serde::Deserialize)]
#[serde(rename_all = "PascalCase")]
struct XboxToken {
    token: String,
    display_claims: DisplayClaims,
}

#[derive(serde::Deserialize)]
struct DisplayClaims {
    xui: Vec<UserHash>,
}

#[derive(serde::Deserialize)]
struct UserHash {
    uhs: String,
}

async fn token_request(
    form: &[(&str, &str)],
    step: MinecraftAuthStep,
) -> Result<RequestWithDate<OAuthToken>, MinecraftAuthenticationError> {
    let res = auth_retry(|| {
        INSECURE_REQWEST_CLIENT
            .post(TOKEN_URL)
            .header("Accept", "application/json")
            .form(form)
            .send()
    })
    .await
    .map_err(|source| MinecraftAuthenticationError::Request { source, step })?;
    let date = get_date_header(res.headers());
    let value = read_json(res, step).await?;
    Ok(RequestWithDate { date, value })
}

async fn post_json<T: DeserializeOwned>(
    url: &str,
    body: serde_json::Value,
    step: MinecraftAuthStep,
) -> Result<T, MinecraftAuthenticationError> {
    let res = auth_retry(|| {
        INSECURE_REQWEST_CLIENT
            .post(url)
            .header("Accept", "application/json")
            .header("User-Agent", MINECRAFT_SERVICES_USER_AGENT)
            .json(&body)
            .send()
    })
    .await
    .map_err(|source| MinecraftAuthenticationError::Request { source, step })?;
    read_json(res, step).await
}

async fn read_json<T: DeserializeOwned>(
    res: reqwest::Response,
    step: MinecraftAuthStep,
) -> Result<T, MinecraftAuthenticationError> {
    let status_code = res.status();
    let raw = res.text().await.map_err(|source| {
        MinecraftAuthenticationError::Request { source, step }
    })?;
    if !status_code.is_success() {
        // Keep the body for the error, but never parse an error as a token.
        return Err(MinecraftAuthenticationError::DeserializeResponse {
            source: serde::de::Error::custom(format!(
                "request failed with status {status_code}"
            )),
            raw,
            step,
            status_code,
        });
    }
    serde_json::from_str(&raw).map_err(|source| {
        MinecraftAuthenticationError::DeserializeResponse {
            source,
            raw,
            step,
            status_code,
        }
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn kestrel_sign_in_page_asks_for_xbox_and_pkce() {
        let url = url::Url::parse(&authorize_url("abc", "xyz")).unwrap();
        assert_eq!(url.host_str(), Some("login.microsoftonline.com"));
        assert_eq!(url.path(), "/consumers/oauth2/v2.0/authorize");
        let q: std::collections::HashMap<_, _> =
            url.query_pairs().into_owned().collect();
        assert_eq!(q["scope"], "XboxLive.signin offline_access");
        assert_eq!(q["code_challenge"], "abc");
        assert_eq!(q["code_challenge_method"], "S256");
        assert_eq!(q["redirect_uri"], REDIRECT_URI);
        assert_eq!(q["state"], "xyz");
        assert!(is_redirect(&format!("{REDIRECT_URI}?code=1&state=xyz")));
        assert!(is_redirect("http://localhost/?code=1&state=xyz"));
        assert!(!is_redirect("http://localhost.example.com/?code=1"));
        assert!(!is_redirect("https://localhost/?code=1"));
        assert!(!is_redirect("http://localhost:8080/?code=1"));
        assert!(!is_redirect(
            "https://login.live.com/oauth20_desktop.srf?code=1"
        ));
    }

    #[test]
    fn kestrel_recognises_errors_from_microsoft_and_mojang() {
        let refresh_error = MinecraftAuthenticationError::DeserializeResponse {
            source: serde::de::Error::custom("x"),
            raw:
                r#"{"error":"invalid_grant","error_description":"AADSTS70000"}"#
                    .into(),
            step: MinecraftAuthStep::RefreshOAuthToken,
            status_code: StatusCode::BAD_REQUEST,
        };
        assert!(is_foreign_token(&refresh_error));
        let mojang = MinecraftAuthenticationError::DeserializeResponse {
            source: serde::de::Error::custom("x"),
            raw: r#"{"path":"/authentication/login_with_xbox","errorMessage":"Invalid app registration, see https://aka.ms/AppRegInfo for more information"}"#.into(),
            step: MinecraftAuthStep::MinecraftToken,
            status_code: StatusCode::FORBIDDEN,
        };
        assert!(is_unapproved_app(&mojang));
        assert!(!is_foreign_token(&mojang));
    }

    #[test]
    fn kestrel_reads_the_xbox_token_shape() {
        let token: XboxToken = serde_json::from_str(
            r#"{"IssueInstant":"2026-01-01T00:00:00Z","NotAfter":"2026-01-02T00:00:00Z","Token":"abc","DisplayClaims":{"xui":[{"uhs":"123"}]}}"#,
        )
        .unwrap();
        assert_eq!(token.token, "abc");
        assert_eq!(token.display_claims.xui[0].uhs, "123");
    }
}
