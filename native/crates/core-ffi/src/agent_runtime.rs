//! Small, allocation-bounded command parser shared by the Android agent boundary.

/// Parse a slash command into its name and raw argument string.
pub fn parse_slash_command(input: &str) -> Option<(String, String)> {
    if input.len() > 16 * 1024 {
        return None;
    }
    let trimmed = input.trim_start();
    let body = trimmed.strip_prefix('/')?;
    if body.starts_with('/') {
        return None;
    }
    let split = body.find(char::is_whitespace).unwrap_or(body.len());
    let name = &body[..split];
    if name.is_empty()
        || name.len() > 64
        || !name.bytes().all(|byte| {
            byte.is_ascii_lowercase()
                || byte.is_ascii_digit()
                || byte == b'/'
                || byte == b'_'
                || byte == b'-'
        })
    {
        return None;
    }
    let arguments = if split == body.len() {
        String::new()
    } else {
        body[split..].trim().to_owned()
    };
    Some((name.to_owned(), arguments))
}

#[cfg(test)]
mod tests {
    use super::parse_slash_command;

    #[test]
    fn parses_command_and_arguments() {
        assert_eq!(
            parse_slash_command("/models local"),
            Some(("models".to_owned(), "local".to_owned()))
        );
    }

    #[test]
    fn rejects_regular_text_and_double_slash() {
        assert_eq!(parse_slash_command("hello"), None);
        assert_eq!(parse_slash_command("//models"), None);
    }

    #[test]
    fn rejects_oversized_input_and_invalid_names() {
        assert_eq!(
            parse_slash_command(&format!("/{}", "a".repeat(16 * 1024))),
            None
        );
        assert_eq!(parse_slash_command("/bad?name"), None);
    }
}
