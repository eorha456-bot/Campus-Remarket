import { Component } from 'react';

export default class ErrorBoundary extends Component {
  constructor(props) {
    super(props);
    this.state = { error: null };
  }

  static getDerivedStateFromError(error) {
    return { error };
  }

  componentDidUpdate(prevProps) {
    if (this.state.error && prevProps.resetKey !== this.props.resetKey) {
      this.setState({ error: null });
    }
  }

  componentDidCatch(error, info) {
    console.error('[ErrorBoundary]', error, info?.componentStack);
  }

  render() {
    if (this.state.error) {
      return (
        <div className="panel feedback" role="alert">
          <h1>화면을 표시하는 중 문제가 생겼어요</h1>
          <p className="muted">
            일시적인 오류일 수 있어요. 다시 시도하거나 홈으로 이동해 주세요.
          </p>
          <div className="actions" style={{ justifyContent: 'center' }}>
            <button
              type="button"
              className="button primary"
              onClick={() => this.setState({ error: null })}
            >
              다시 시도
            </button>
            <a className="button" href="#/">
              홈으로 이동
            </a>
          </div>
        </div>
      );
    }
    return this.props.children;
  }
}
