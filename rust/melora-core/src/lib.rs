//! Melora core - everything platform independent, shared by the Android app.
//!
//! The YouTube Music client (`ytm`) is the same code that powers Melora-Desk;
//! `transport` plugs a plain HTTPS client into it.

pub mod timeutil;
pub mod transport;
pub mod ytm;
