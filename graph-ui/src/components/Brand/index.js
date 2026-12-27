import Mark from '../../assets/mark.svg';
import c from './index.module.scss';

/** Dấu hiệu và tên của ứng dụng. */
const Brand = ({large = false}) => (
    <span className={`${c.brand} ${large ? c.large : ''}`}>
        <img src={Mark} alt='Graph Platform' />
        <span aria-hidden='true'>Graph Platform</span>
    </span>
);

export default Brand;
