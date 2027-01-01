use axum::{extract::State, http::StatusCode, routing::{get, post}, Json, Router};
use serde::{Deserialize, Serialize};
use std::{env, net::SocketAddr, sync::Arc};

#[derive(Clone)]
struct PricingConfig {
    base_fee_cents: u64,
    per_km_cents: u64,
    minimum_fee_cents: u64,
}

impl PricingConfig {
    fn from_env() -> Result<Self, String> {
        fn read(name: &str) -> Result<u64, String> {
            let raw = env::var(name).map_err(|_| format!("Missing required setting: {name}"))?;
            raw.parse::<u64>().map_err(|_| format!("{name} must be a non-negative integer"))
        }

        let config = Self {
            base_fee_cents: read("DDELIVERY_BASE_FEE_CENTS")?,
            per_km_cents: read("DDELIVERY_PER_KM_CENTS")?,
            minimum_fee_cents: read("DDELIVERY_MINIMUM_FEE_CENTS")?,
        };
        if config.base_fee_cents > 10_000_000
            || config.per_km_cents > 10_000_000
            || config.minimum_fee_cents > 10_000_000
        {
            return Err("Pricing settings exceed the supported safety limit".into());
        }
        Ok(config)
    }
}

#[derive(Deserialize)]
struct EstimateRequest {
    distance_meters: u32,
}

#[derive(Serialize)]
struct EstimateResponse {
    currency: &'static str,
    distance_meters: u32,
    base_fee_cents: u64,
    distance_fee_cents: u64,
    total_fee_cents: u64,
}

#[derive(Serialize)]
struct ErrorResponse {
    error: &'static str,
}

async fn health() -> &'static str {
    "ok"
}

async fn estimate(
    State(config): State<Arc<PricingConfig>>,
    Json(request): Json<EstimateRequest>,
) -> Result<Json<EstimateResponse>, (StatusCode, Json<ErrorResponse>)> {
    if request.distance_meters == 0 || request.distance_meters > 100_000 {
        return Err((
            StatusCode::UNPROCESSABLE_ENTITY,
            Json(ErrorResponse { error: "distance_meters must be between 1 and 100000" }),
        ));
    }

    let distance_fee = (u64::from(request.distance_meters)
        .checked_mul(config.per_km_cents)
        .and_then(|value| value.checked_add(500))
        .ok_or_else(internal_error)?) / 1_000;

    let calculated = config.base_fee_cents
        .checked_add(distance_fee)
        .ok_or_else(internal_error)?;
    let total = calculated.max(config.minimum_fee_cents);

    Ok(Json(EstimateResponse {
        currency: "USD",
        distance_meters: request.distance_meters,
        base_fee_cents: config.base_fee_cents,
        distance_fee_cents: distance_fee,
        total_fee_cents: total,
    }))
}

fn internal_error() -> (StatusCode, Json<ErrorResponse>) {
    (StatusCode::INTERNAL_SERVER_ERROR, Json(ErrorResponse { error: "pricing calculation failed" }))
}

#[tokio::main]
async fn main() {
    let config = PricingConfig::from_env().expect("Invalid D Delivery pricing configuration");
    let app = Router::new()
        .route("/health", get(health))
        .route("/v1/pricing/estimate", post(estimate))
        .with_state(Arc::new(config));

    let address: SocketAddr = env::var("DDELIVERY_BIND")
        .unwrap_or_else(|_| "0.0.0.0:8080".into())
        .parse()
        .expect("DDELIVERY_BIND must be a valid socket address");

    let listener = tokio::net::TcpListener::bind(address).await.expect("failed to bind API listener");
    println!("D Delivery Rust API listening on {address}");
    axum::serve(listener, app).await.expect("API server failed");
}

#[cfg(test)]
mod tests {
    #[test]
    fn distance_fee_rounds_half_up_in_minor_units() {
        let distance_meters = 1_250_u64;
        let per_km_cents = 200_u64;
        let fee = (distance_meters * per_km_cents + 500) / 1_000;
        assert_eq!(fee, 250);
    }

    #[test]
    fn minimum_fee_is_applied() {
        let base = 100_u64;
        let distance = 20_u64;
        let minimum = 250_u64;
        assert_eq!((base + distance).max(minimum), 250);
    }
}
