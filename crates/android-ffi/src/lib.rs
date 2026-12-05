//! UniFFI bridge exposing DegenView's pure Rust core (`degenview-market-core`,
//! `degenview-market`, `degenview-chart-core`) to Android (Kotlin / Jetpack Compose).

use degenview_chart_core::axis::price::{self, PriceAxis};
use degenview_market_core::{DataSource, Kline};
use thiserror::Error;

uniffi::setup_scaffolding!();

/// Errors returned across the FFI boundary to Kotlin.
#[derive(Debug, Error, uniffi::Error)]
pub enum EngineError {
    #[error("Network request failed: {message}")]
    Network { message: String },
    #[error("Invalid response payload: {message}")]
    Parse { message: String },
    #[error("Unsupported data source: {source_name}")]
    UnsupportedSource { source_name: String },
}

/// A single OHLCV candle mapped from `degenview_market_core::Kline`.
#[derive(Clone, Debug, uniffi::Record)]
pub struct FfiKline {
    pub open_time: i64,
    pub close_time: i64,
    pub open: f64,
    pub high: f64,
    pub low: f64,
    pub close: f64,
    pub volume: f64,
}

impl From<Kline> for FfiKline {
    fn from(k: Kline) -> Self {
        Self {
            open_time: k.open_time,
            close_time: k.close_time,
            open: k.open,
            high: k.high,
            low: k.low,
            close: k.close,
            volume: k.volume,
        }
    }
}

/// A labelled price tick computed by `degenview_chart_core::axis::price`.
#[derive(Clone, Debug, uniffi::Record)]
pub struct FfiPriceMark {
    pub value: f64,
    pub bold: bool,
}

/// Metadata for a supported market data source.
#[derive(Clone, Debug, uniffi::Record)]
pub struct FfiDataSourceInfo {
    pub slug: String,
    pub display_name: String,
}

/// Stateful entry point held by the Android app (typically as a singleton in ViewModel/DI).
#[derive(uniffi::Object)]
pub struct DegenViewEngine {
    agent: ureq::Agent,
}

#[uniffi::export]
impl DegenViewEngine {
    #[uniffi::constructor]
    pub fn new() -> Self {
        Self {
            agent: ureq::Agent::new_with_defaults(),
        }
    }

    /// Lists every market data source known to `degenview-market-core`.
    pub fn supported_sources(&self) -> Vec<FfiDataSourceInfo> {
        DataSource::ALL
            .iter()
            .map(|source| FfiDataSourceInfo {
                slug: source.watchlist_slug().to_string(),
                display_name: source.display_name().to_string(),
            })
            .collect()
    }

    /// Computes TradingView-compatible price axis tick marks using `degenview-chart-core`.
    pub fn price_axis_marks(
        &self,
        top: f64,
        bottom: f64,
        height: f32,
        font_size: f32,
        decimals: Option<i32>,
        logarithmic: bool,
    ) -> Vec<FfiPriceMark> {
        let range = (top - bottom).abs();
        if range == 0.0 || height <= 0.0 {
            return Vec::new();
        }
        let y_mapper = |price: f64| -> f32 {
            if logarithmic && top > 0.0 && bottom > 0.0 && price > 0.0 {
                let top_ln = top.ln();
                let bot_ln = bottom.ln();
                let frac = (top_ln - price.ln()) / (top_ln - bot_ln);
                (frac as f32) * height
            } else {
                let frac = (top - price) / (top - bottom);
                (frac as f32) * height
            }
        };
        let axis = PriceAxis {
            top,
            bottom,
            height,
            min_gap: price::min_gap(font_size),
            decimals: decimals.and_then(|d| u32::try_from(d).ok()),
            logarithmic,
            y: &y_mapper,
        };
        price::marks(&axis)
            .into_iter()
            .map(|mark| FfiPriceMark {
                value: mark.value,
                bold: mark.bold,
            })
            .collect()
    }

    /// Fetches historical OHLCV candles.
    ///
    /// Phase 1 supports Binance spot (`BINANCE`); subsequent phases will route all venues
    /// through `degenview_market::Venues`.
    pub fn fetch_klines(
        &self,
        source_slug: String,
        symbol: String,
        interval: String,
        limit: i32,
    ) -> Result<Vec<FfiKline>, EngineError> {
        let clamped = limit.clamp(1, 1000) as u32;
        match source_slug.to_uppercase().as_str() {
            "BINANCE" => self.fetch_binance_klines(&symbol, &interval, clamped),
            other => Err(EngineError::UnsupportedSource {
                source_name: other.to_string(),
            }),
        }
    }
}

impl DegenViewEngine {
    fn fetch_binance_klines(
        &self,
        symbol: &str,
        interval: &str,
        limit: u32,
    ) -> Result<Vec<FfiKline>, EngineError> {
        let url = format!(
            "https://api.binance.com/api/v3/klines?symbol={}&interval={}&limit={}",
            symbol.to_uppercase(),
            interval,
            limit
        );
        let mut response = self
            .agent
            .get(&url)
            .call()
            .map_err(|err| EngineError::Network {
                message: err.to_string(),
            })?;
        let body = response
            .body_mut()
            .read_to_string()
            .map_err(|err| EngineError::Network {
                message: err.to_string(),
            })?;
        let raw_rows: Vec<Vec<serde_json::Value>> =
            serde_json::from_str(&body).map_err(|err| EngineError::Parse {
                message: err.to_string(),
            })?;

        let mut out = Vec::with_capacity(raw_rows.len());
        for row in raw_rows {
            if row.len() < 7 {
                continue;
            }
            let parse_f64 = |idx: usize| -> Result<f64, EngineError> {
                row[idx]
                    .as_str()
                    .ok_or_else(|| EngineError::Parse {
                        message: format!("Expected string number at index {idx}"),
                    })?
                    .parse::<f64>()
                    .map_err(|err| EngineError::Parse {
                        message: err.to_string(),
                    })
            };
            let kline = Kline {
                open_time: row[0].as_i64().unwrap_or_default(),
                open: parse_f64(1)?,
                high: parse_f64(2)?,
                low: parse_f64(3)?,
                close: parse_f64(4)?,
                volume: parse_f64(5)?,
                close_time: row[6].as_i64().unwrap_or_default(),
            };
            out.push(FfiKline::from(kline));
        }
        Ok(out)
    }
}
